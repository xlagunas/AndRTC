import Shared
import XCTest

@testable import Viv

/// Against a real signaling server (viv-node). They are skipped without `VIV_SIGNALING_URL`: see iosApp/README.md.
final class SocketIOConnectionTests: XCTestCase {
    private var server: URL!
    private var connections: [SocketIOConnection] = []
    private var proxy: TcpProxy?

    override func setUpWithError() throws {
        guard let url = ProcessInfo.processInfo.environment["VIV_SIGNALING_URL"] else {
            throw XCTSkip("VIV_SIGNALING_URL is not set")
        }
        server = URL(string: url)
    }

    override func tearDown() {
        connections.forEach { $0.disconnect() }
        proxy?.stop()
    }

    private func connection(to url: URL? = nil) -> SocketIOConnection {
        let connection = SocketIOConnection(url: url ?? server)
        connections.append(connection)
        return connection
    }

    private func connected(to url: URL? = nil) -> SocketIOConnection {
        let connection = connection(to: url)
        let isConnected = expectation(description: "connected")
        isConnected.assertForOverFulfill = false
        connection.onConnected { isConnected.fulfill() }
        connection.connect()
        wait(for: [isConnected], timeout: 10)
        return connection
    }

    private func directMessage(to id: String, _ text: String) -> String {
        #"{"from":"me","to":"\#(id)","type":"OFFER","data":"\#(text)"}"#
    }

    func test_givenServer_whenConnected_thenHasAnIdBeforeTheListenersRun() {
        let connection = connection()
        let isConnected = expectation(description: "connected")
        var idInListener: String?
        connection.onConnected {
            idInListener = connection.id
            isConnected.fulfill()
        }
        XCTAssertNil(connection.id)

        connection.connect()

        wait(for: [isConnected], timeout: 10)
        XCTAssertFalse(try XCTUnwrap(idInListener).isEmpty)
        XCTAssertEqual(connection.id, idInListener)
    }

    func test_givenTwoInARoom_whenTheSecondJoins_thenTheFirstHearsNewUserWithItsId() throws {
        let room = UUID().uuidString
        let first = connected()
        let second = connected()
        let heard = expectation(description: "NEW_USER")
        var newUser: String?
        _ = first.on(event: "NEW_USER") {
            newUser = $0
            heard.fulfill()
        }

        // The server handles the events of a client in order: when the message arrives, the first is in the room.
        let isInRoom = expectation(description: "the first is in the room")
        _ = second.on(event: "DIRECT_MESSAGE") { _ in isInRoom.fulfill() }

        first.emit(event: "JOIN_ROOM", data: room)
        first.emit(event: "DIRECT_MESSAGE", data: directMessage(to: try XCTUnwrap(second.id), "joined"))
        wait(for: [isInRoom], timeout: 10)
        second.emit(event: "JOIN_ROOM", data: room)

        wait(for: [heard], timeout: 10)
        XCTAssertEqual(newUser, second.id)
    }

    func test_givenDirectMessage_whenSent_thenOnlyItsReceiverGetsIt() throws {
        let sender = connected()
        let receiver = connected()
        let other = connected()
        let received = expectation(description: "received")
        let notForThem = expectation(description: "not for them")
        notForThem.isInverted = true
        var message: String?
        _ = receiver.on(event: "DIRECT_MESSAGE") {
            message = $0
            received.fulfill()
        }
        _ = other.on(event: "DIRECT_MESSAGE") { _ in notForThem.fulfill() }
        let sent = directMessage(to: try XCTUnwrap(receiver.id), "línia\\n1")

        sender.emit(event: "DIRECT_MESSAGE", data: sent)

        wait(for: [received], timeout: 10)
        wait(for: [notForThem], timeout: 0.5)
        XCTAssertEqual(message, sent)
    }

    func test_givenCancelledSubscription_whenEventArrives_thenItIsNotCalled() throws {
        let sender = connected()
        let receiver = connected()
        let cancelled = expectation(description: "cancelled")
        cancelled.isInverted = true
        let stillThere = expectation(description: "still there")
        let subscription = receiver.on(event: "DIRECT_MESSAGE") { _ in cancelled.fulfill() }
        _ = receiver.on(event: "DIRECT_MESSAGE") { _ in stillThere.fulfill() }

        subscription.cancel()
        sender.emit(event: "DIRECT_MESSAGE", data: directMessage(to: try XCTUnwrap(receiver.id), "1"))

        wait(for: [stillThere], timeout: 10)
        wait(for: [cancelled], timeout: 0.2)
    }

    func test_givenNotConnectedYet_whenEmitting_thenItIsSentInOrderOnConnecting() throws {
        let receiver = connected()
        let sender = connection()
        let received = expectation(description: "received")
        received.expectedFulfillmentCount = 3
        var messages: [String] = []
        _ = receiver.on(event: "DIRECT_MESSAGE") {
            messages.append($0)
            received.fulfill()
        }
        let id = try XCTUnwrap(receiver.id)
        let sent = ["1", "2", "3"].map { directMessage(to: id, $0) }

        sent.forEach { sender.emit(event: "DIRECT_MESSAGE", data: $0) }
        sender.connect()

        wait(for: [received], timeout: 10)
        XCTAssertEqual(messages, sent)
    }

    func test_givenLostConnection_whenTheNetworkIsBack_thenReconnectsAndSendsWhatWaited() throws {
        let receiver = connected()
        let received = expectation(description: "received")
        var message: String?
        _ = receiver.on(event: "DIRECT_MESSAGE") {
            message = $0
            received.fulfill()
        }
        let sent = directMessage(to: try XCTUnwrap(receiver.id), "after")
        let proxy = try TcpProxy(to: server)
        self.proxy = proxy
        let connection = connected(to: proxy.url)
        let firstId = try XCTUnwrap(connection.id)

        proxy.cut()
        awaitUntil("the loss is noticed") { connection.id == nil }
        connection.emit(event: "DIRECT_MESSAGE", data: sent)
        // Long enough for an attempt to fail.
        Thread.sleep(forTimeInterval: 1.5)
        XCTAssertNil(connection.id)
        let reconnected = expectation(description: "reconnected")
        connection.onConnected { reconnected.fulfill() }
        proxy.restore()

        wait(for: [reconnected, received], timeout: 10)
        XCTAssertNotEqual(try XCTUnwrap(connection.id), firstId)
        XCTAssertEqual(message, sent)
    }

    func test_givenDisconnected_whenWaiting_thenDoesNotReconnect() throws {
        let connection = connected()
        let reconnected = expectation(description: "reconnected")
        reconnected.isInverted = true
        connection.onConnected { reconnected.fulfill() }

        connection.disconnect()

        wait(for: [reconnected], timeout: 3)
        XCTAssertNil(connection.id)
    }

    func test_givenLostConnection_whenDisconnected_thenStopsTrying() throws {
        let proxy = try TcpProxy(to: server)
        self.proxy = proxy
        let connection = connected(to: proxy.url)
        proxy.cut()
        awaitUntil("the loss is noticed") { connection.id == nil }
        let reconnected = expectation(description: "reconnected")
        reconnected.isInverted = true
        connection.onConnected { reconnected.fulfill() }

        connection.disconnect()
        proxy.restore()

        wait(for: [reconnected], timeout: 4)
    }
}

extension XCTestCase {
    /// Waits, at most 10 s, without blocking the main thread.
    func awaitUntil(_ what: String, timeout: TimeInterval = 10, _ condition: @escaping () -> Bool) {
        let met = XCTNSPredicateExpectation(predicate: NSPredicate { _, _ in condition() }, object: nil)
        met.expectationDescription = what
        wait(for: [met], timeout: timeout)
    }
}

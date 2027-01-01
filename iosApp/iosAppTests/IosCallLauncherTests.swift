import Shared
import UIKit
import XCTest

@testable import Viv

final class IosCallLauncherTests: XCTestCase {
    private final class FakeCall: OpenCall {
        let target: CallTarget
        let onClosed: () -> Void
        let controller = UIViewController()
        private(set) var closes = 0

        init(target: CallTarget, onClosed: @escaping () -> Void) {
            self.target = target
            self.onClosed = onClosed
            controller.modalPresentationStyle = .fullScreen
        }

        func close() { closes += 1 }
    }

    private let home = UIViewController()
    private var testWindow: TestWindow!
    private var calls: [FakeCall] = []
    private var awake: [Bool] = []
    private lazy var launcher = IosCallLauncher(
        presenter: { [home] in home },
        createCall: { [unowned self] target, onClosed in
            let call = FakeCall(target: target, onClosed: { onClosed() })
            calls.append(call)
            return call
        },
        keepAwake: { [unowned self] in awake.append($0.boolValue) },
        animated: false
    )

    override func setUpWithError() throws {
        testWindow = try TestWindow(root: home)
    }

    override func tearDown() {
        testWindow.close()
    }

    private func callJordi() {
        launcher.start(contactId: 7, contactName: "Jordi", contactUsername: "jordi", contactImageUrl: "http://image")
    }

    private func awaitOnScreen(_ controller: UIViewController?) {
        awaitUntil("on screen") { self.home.presentedViewController === controller }
    }

    func test_givenContacts_whenCalling_thenTheCallCoversTheScreen() {
        callJordi()

        awaitOnScreen(calls[0].controller)
        awaitUntil("in the window") { self.calls[0].controller.view.window != nil }
        let contact = (calls[0].target as? CallTargetOutgoing)?.contact
        XCTAssertEqual(contact, CallContact(id: 7, name: "Jordi", username: "jordi", imageUrl: "http://image"))
    }

    func test_givenRoom_whenJoining_thenTheCallCoversTheScreen() {
        launcher.join(roomId: "room-1")

        awaitOnScreen(calls[0].controller)
        XCTAssertEqual((calls[0].target as? CallTargetIncoming)?.roomId, "room-1")
    }

    func test_givenACall_whenCallingAgainOrJoining_thenItIsIgnored() {
        callJordi()
        callJordi()
        launcher.join(roomId: "room-1")

        XCTAssertEqual(calls.count, 1)
        awaitOnScreen(calls[0].controller)
    }

    func test_givenACall_whenClosedTwice_thenTheScreenGoesAndItIsReleasedOnce() {
        callJordi()
        awaitOnScreen(calls[0].controller)

        calls[0].onClosed()
        calls[0].onClosed()

        awaitOnScreen(nil)
        XCTAssertEqual(calls[0].closes, 1)
    }

    func test_givenAFinishedCall_whenCallingAgain_thenAnotherOpensAndTheFirstCannotCloseIt() {
        callJordi()
        awaitOnScreen(calls[0].controller)
        calls[0].onClosed()
        awaitOnScreen(nil)

        callJordi()

        XCTAssertEqual(calls.count, 2)
        awaitOnScreen(calls[1].controller)
        calls[0].onClosed()
        XCTAssertEqual(calls[1].closes, 0)
        XCTAssertTrue(home.presentedViewController === calls[1].controller)
    }

    func test_givenACall_whenItEnds_thenThePhoneMayLockAgain() {
        callJordi()
        awaitOnScreen(calls[0].controller)
        XCTAssertEqual(awake, [true])

        calls[0].onClosed()

        XCTAssertEqual(awake, [true, false])
    }
}

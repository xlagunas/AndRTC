import Foundation
import os
import Shared
import SocketIO

private let log = Logger(subsystem: "dev.xlagunas.viv", category: "SocketIOConnection")

/// The iOS `SignalingConnection`: the Swift Socket.IO client.
///
/// It reconnects by itself instead of leaving it to the library, which starts again on a timer even while the
/// previous attempt is still running. Here every attempt is a new client, made once the previous one has failed.
final class SocketIOConnection: SignalingConnection {
    private static let retryWaits: [TimeInterval] = [1, 2, 4, 5]
    private static let attemptLimit: TimeInterval = 20

    private struct Message {
        let event: String
        let data: String
    }

    private let url: URL

    /// The library is not thread-safe: it is only used on this queue, like the state below.
    private let queue = DispatchQueue(label: "dev.xlagunas.viv.signaling")
    private let queueKey = DispatchSpecificKey<Bool>()
    private var isWanted = false
    private var manager: SocketManager?
    private var failedAttempts = 0
    /// What is waiting for a connection: the library drops what it is given without one.
    private var outbox: [Message] = []

    /// Guards what any thread may use.
    private let lock = NSLock()
    private var currentId: String?
    private var listeners: [(id: UUID, event: String, listener: (String) -> Void)] = []
    private var connectionListeners: [() -> Void] = []

    init(url: URL) {
        self.url = url
        queue.setSpecific(key: queueKey, value: true)
    }

    var id: String? { lock.withLock { currentId } }

    func connect() {
        onQueue { [self] in
            guard !isWanted else { return }
            isWanted = true
            startAttempt()
        }
    }

    func disconnect() {
        lock.withLock {
            currentId = nil
            // It is for good. The listeners are Kotlin and hold their owner, which holds this: neither would be freed.
            listeners.removeAll()
            connectionListeners.removeAll()
        }
        onQueue { [self] in
            isWanted = false
            failedAttempts = 0
            outbox.removeAll()
            closeManager()
            // Again, in case it connected in between.
            lock.withLock { currentId = nil }
        }
    }

    func emit(event: String, data: String) {
        onQueue { [self] in
            let message = Message(event: event, data: data)
            if let socket = manager?.defaultSocket, socket.status == .connected {
                socket.emit(message.event, message.data)
            } else {
                outbox.append(message)
            }
        }
    }

    func on(event: String, listener: @escaping (String) -> Void) -> SignalingConnectionSubscription {
        let id = UUID()
        lock.withLock { listeners.append((id, event, listener)) }
        return Subscription { [weak self] in
            guard let self else { return }
            lock.withLock { self.listeners.removeAll { $0.id == id } }
        }
    }

    func onConnected(listener: @escaping () -> Void) {
        lock.withLock { connectionListeners.append(listener) }
    }

    /// At once when already on the queue, so that what a listener sends goes before what was waiting.
    private func onQueue(_ work: @escaping () -> Void) {
        if DispatchQueue.getSpecific(key: queueKey) == true { work() } else { queue.async(execute: work) }
    }

    // MARK: On the queue

    private func startAttempt() {
        let manager = SocketManager(socketURL: url, config: [.reconnects(false), .handleQueue(queue)])
        self.manager = manager
        let socket = manager.defaultSocket
        socket.on(clientEvent: .connect) { [weak self, weak manager] _, _ in
            guard let self, let manager, manager === self.manager else { return }
            connected(manager.defaultSocket)
        }
        socket.on(clientEvent: .disconnect) { [weak self, weak manager] data, _ in
            guard let self, let manager else { return }
            failed(manager, reason: data.first as? String)
        }
        socket.onAny { [weak self] in self?.received($0) }
        socket.connect()
        queue.asyncAfter(deadline: .now() + Self.attemptLimit) { [weak self, weak manager] in
            guard let self, let manager, manager.defaultSocket.status != .connected else { return }
            failed(manager, reason: "Timeout")
        }
    }

    private func connected(_ socket: SocketIOClient) {
        failedAttempts = 0
        lock.withLock { currentId = socket.sid }
        lock.withLock { connectionListeners }.forEach { $0() }
        let waiting = outbox
        outbox.removeAll()
        waiting.forEach { socket.emit($0.event, $0.data) }
    }

    private func failed(_ failedManager: SocketManager, reason: String?) {
        guard failedManager === manager else { return }
        log.info("Connection lost: \(reason ?? "unknown", privacy: .public)")
        lock.withLock { currentId = nil }
        closeManager()
        let wait = Self.retryWaits[min(failedAttempts, Self.retryWaits.count - 1)]
        failedAttempts += 1
        queue.asyncAfter(deadline: .now() + wait) { [weak self] in
            guard let self, isWanted, manager == nil else { return }
            startAttempt()
        }
    }

    private func closeManager() {
        guard let closing = manager else { return }
        // First, so that its last events are ignored.
        manager = nil
        closing.defaultSocket.disconnect()
        closing.disconnect()
    }

    private func received(_ event: SocketAnyEvent) {
        guard let data = event.items?.first as? String else { return }
        let interested = lock.withLock { listeners.filter { $0.event == event.event } }
        interested.forEach { $0.listener(data) }
    }
}

private final class Subscription: SignalingConnectionSubscription {
    private let onCancel: () -> Void

    init(onCancel: @escaping () -> Void) {
        self.onCancel = onCancel
    }

    func cancel() {
        onCancel()
    }
}

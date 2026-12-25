import Foundation
import Network

/// A TCP proxy on this machine, to cut the network between a client and the server.
final class TcpProxy {
    private let queue = DispatchQueue(label: "TcpProxy")
    private let target: NWEndpoint
    private let listener: NWListener
    private var connections: [NWConnection] = []
    private var isCut = false

    var url: URL { URL(string: "http://localhost:\(listener.port!.rawValue)")! }

    init(to url: URL) throws {
        target = .hostPort(host: .init(url.host!), port: .init(rawValue: UInt16(url.port ?? 80))!)
        listener = try NWListener(using: .tcp, on: .any)
        let ready = DispatchSemaphore(value: 0)
        listener.stateUpdateHandler = { if case .ready = $0 { ready.signal() } }
        listener.newConnectionHandler = { [weak self] in self?.accept($0) }
        listener.start(queue: queue)
        guard ready.wait(timeout: .now() + 5) == .success else { throw URLError(.cannotConnectToHost) }
    }

    /// Closes every connection, and any new one, until `restore`.
    func cut() {
        queue.sync {
            isCut = true
            connections.forEach { $0.cancel() }
            connections.removeAll()
        }
    }

    func restore() {
        queue.sync { isCut = false }
    }

    func stop() {
        cut()
        listener.cancel()
    }

    private func accept(_ client: NWConnection) {
        guard !isCut else { return client.cancel() }
        let server = NWConnection(to: target, using: .tcp)
        connections += [client, server]
        client.start(queue: queue)
        server.start(queue: queue)
        pipe(from: client, to: server)
        pipe(from: server, to: client)
    }

    private func pipe(from source: NWConnection, to destination: NWConnection) {
        source.receive(minimumIncompleteLength: 1, maximumLength: 65536) { [weak self] data, _, isComplete, error in
            if let data { destination.send(content: data, completion: .contentProcessed { _ in }) }
            if isComplete || error != nil {
                source.cancel()
                destination.cancel()
            } else {
                self?.pipe(from: source, to: destination)
            }
        }
    }
}

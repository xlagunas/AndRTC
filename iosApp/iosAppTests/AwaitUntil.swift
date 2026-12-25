import XCTest

extension XCTestCase {
    /// Waits, at most `timeout` seconds, while the main thread goes on working.
    func awaitUntil(
        _ what: String,
        timeout: TimeInterval = 10,
        file: StaticString = #filePath,
        line: UInt = #line,
        _ condition: () -> Bool
    ) {
        let deadline = Date(timeIntervalSinceNow: timeout)
        while !condition() {
            guard Date() < deadline else { return XCTFail("Not in \(timeout) s: \(what)", file: file, line: line) }
            RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.02))
        }
    }
}

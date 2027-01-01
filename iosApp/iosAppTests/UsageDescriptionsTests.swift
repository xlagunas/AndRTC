import XCTest

final class UsageDescriptionsTests: XCTestCase {
    /// A call on the same Wi-Fi goes straight to the other phone, which iOS asks about too.
    func test_givenEachLanguage_thenEveryPermissionOfACallIsExplained() throws {
        for language in ["en", "ca", "es"] {
            let path = try XCTUnwrap(Bundle.main.path(forResource: language, ofType: "lproj"))
            let bundle = try XCTUnwrap(Bundle(path: path))
            for key in ["NSCameraUsageDescription", "NSMicrophoneUsageDescription", "NSLocalNetworkUsageDescription"] {
                XCTAssertNotNil(Bundle.main.object(forInfoDictionaryKey: key), key)
                XCTAssertNotEqual(bundle.localizedString(forKey: key, value: nil, table: "InfoPlist"), key, language)
            }
        }
    }
}

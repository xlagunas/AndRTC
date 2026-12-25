// swift-tools-version:5.9
import PackageDescription

// The WebRTC of webrtc-sdk, straight from its release. Their own package of this version cannot be resolved:
// its manifest asks for a platform that its tools version does not know. See iosApp/README.md.
let package = Package(
    name: "WebRTC",
    platforms: [.iOS(.v13)],
    products: [.library(name: "WebRTC", targets: ["WebRTC"])],
    targets: [
        .binaryTarget(
            name: "WebRTC",
            url: "https://github.com/webrtc-sdk/Specs/releases/download/150.7871.01/WebRTC.xcframework.zip",
            checksum: "03815cdf2f6a0ed328c94d74cce8fd1b8d2b6e95e2b37eab66795012fcecfdfa"
        ),
    ]
)

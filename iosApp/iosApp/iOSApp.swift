import Shared
import SwiftUI

@main
struct iOSApp: App {
    private let viv: VivIosApp

    init() {
        guard let baseUrl = Bundle.main.object(forInfoDictionaryKey: "VivBaseUrl") as? String else {
            fatalError("VivBaseUrl is missing in Info.plist")
        }
        #if DEBUG
            viv = VivIosApp(baseUrl: baseUrl, debug: true)
        #else
            viv = VivIosApp(baseUrl: baseUrl, debug: false)
        #endif
    }

    var body: some Scene {
        WindowGroup {
            // Compose handles the safe areas and the keyboard.
            ComposeRoot(viv: viv).ignoresSafeArea()
        }
    }
}

private struct ComposeRoot: UIViewControllerRepresentable {
    let viv: VivIosApp

    func makeUIViewController(context _: Context) -> UIViewController {
        viv.viewController()
    }

    func updateUIViewController(_: UIViewController, context _: Context) {}
}

import GoogleSignIn
import Shared
import SwiftUI

@main
struct iOSApp: App {
    private let viv: VivIosApp

    init() {
        #if DEBUG
            let debug = true
        #else
            let debug = false
        #endif
        viv = VivIosApp(
            baseUrl: Self.setting("VivBaseUrl"),
            websocketUrl: Self.setting("VivWebsocketUrl"),
            debug: debug,
            nativeCalls: IosNativeCalls(),
            nativeGoogle: Self.google()
        )
    }

    private static func google() -> NativeGoogle? {
        #if E2E
            E2eGoogle()
        #else
            GoogleSettings(clientId: Bundle.main.object(forInfoDictionaryKey: "GIDClientID") as? String).make()
        #endif
    }

    private static func setting(_ key: String) -> String {
        guard let value = Bundle.main.object(forInfoDictionaryKey: key) as? String, !value.isEmpty else {
            fatalError("\(key) is missing in Info.plist")
        }
        return value
    }

    var body: some Scene {
        WindowGroup {
            // Compose handles the safe areas and the keyboard.
            ComposeRoot(viv: viv).ignoresSafeArea()
                .onOpenURL { url in
                    if GIDSignIn.sharedInstance.handle(url) { return }
                    #if DEBUG
                        join(url)
                    #endif
                }
        }
    }

    #if DEBUG
        /// `viv-debug://join?room=ID`, to answer a call while there are no pushes. Not in the App Store build.
        private func join(_ url: URL) {
            guard url.scheme == "viv-debug", url.host == "join",
                  let items = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems,
                  let room = items.first(where: { $0.name == "room" })?.value, !room.isEmpty else { return }
            viv.joinRoom(roomId: room)
        }
    #endif
}

private struct ComposeRoot: UIViewControllerRepresentable {
    let viv: VivIosApp

    func makeUIViewController(context _: Context) -> UIViewController {
        viv.viewController()
    }

    func updateUIViewController(_: UIViewController, context _: Context) {}
}

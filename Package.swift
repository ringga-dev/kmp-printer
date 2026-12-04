// swift-tools-version:5.9
import PackageDescription

// Local XCFramework target for in-repo Apple development.
// To consume a published release remotely via SwiftPM, replace `path` with:
//   url: "https://github.com/ringga-dev/kmp-printer/releases/download/v<VERSION>/KmpPrinter.xcframework.zip",
//   checksum: "<SHA256_FROM_RELEASE_NOTES>"
let package = Package(
    name: "KmpPrinter",
    platforms: [
        .iOS(.v14),
        .macOS(.v12)
    ],
    products: [
        .library(
            name: "KmpPrinter",
            targets: ["KmpPrinter"]
        ),
    ],
    targets: [
        .binaryTarget(
            name: "KmpPrinter",
            path: "./printer/umbrella/build/XCFrameworks/release/KmpPrinter.xcframework"
        )
    ]
)

// swift-tools-version:6.0
import PackageDescription

// The looks of `one.tearoom:looks` for the apps' iPhone and Mac sides (kit ADR-0012). No external packages.
let package = Package(
    name: "TearoomLooks",
    platforms: [.iOS(.v17), .macOS(.v14)],
    products: [
        .library(name: "TearoomLooks", targets: ["TearoomLooks"]),
        .library(name: "TearoomWash", targets: ["TearoomWash"]),
    ],
    targets: [
        // The colours of the looks from one hue: pure Foundation, the same numbers as the Android module.
        .target(name: "TearoomLooks", path: "Sources/TearoomLooks"),

        // The watercolour picture and its tint, drawn with Core Image; no UIKit or SwiftUI.
        .target(
            name: "TearoomWash",
            dependencies: ["TearoomLooks"],
            path: "Sources/TearoomWash",
            resources: [.copy("looks_wash.png")]
        ),
        .testTarget(
            name: "TearoomLooksTests",
            dependencies: ["TearoomLooks", "TearoomWash"],
            path: "Tests/TearoomLooksTests"
        ),
    ]
)

// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "BagiRataCore",
    platforms: [
        .iOS(.v16),
        .macOS(.v14),
    ],
    products: [
        .library(
            name: "BagiRataCore",
            targets: ["BagiRataCore"]
        ),
    ],
    targets: [
        .target(
            name: "BagiRataCore",
            path: "BagiRata/Core"
        ),
        .testTarget(
            name: "BagiRataCoreTests",
            dependencies: ["BagiRataCore"],
            path: "BagiRataTests"
        ),
    ]
)

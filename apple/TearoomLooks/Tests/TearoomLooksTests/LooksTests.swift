import ImageIO
import XCTest
@testable import TearoomLooks
@testable import TearoomWash

/// The looks of kit ADR-0009 and ADR-0012: the same colours as the Android module, readable at every hue, and
/// the same picture of the wash.
final class LooksTests: XCTestCase {

    /// The root of tearoom-android-kit: this package lives in its `apple/TearoomLooks`.
    private static func kit() throws -> URL {
        URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .deletingLastPathComponent().deletingLastPathComponent()
    }

    private struct Row: Decodable {
        var look: String
        var hue: Int
        var dark: Bool
        var ground, ground_end, ground_ink, ground_muted, ground_accent, ground_on_accent: String
        var bar, surface, sheet, ink, muted, line, accent, on_accent, edge, shadow: String
        var wash: [String]
        var strength: Double
    }

    /// Rounding may differ by one step between a language and the next.
    private func assertSame(_ want: String, _ have: UInt32, _ what: String) {
        let wanted = UInt32(want, radix: 16)!
        for shift: UInt32 in [24, 16, 8, 0] {
            let difference = abs(Int(wanted >> shift & 0xFF) - Int(have >> shift & 0xFF))
            XCTAssertLessThanOrEqual(difference, 1, "\(what): \(want) is not \(String(have, radix: 16))")
        }
    }

    func testColoursMatchTheVectorsOfBothSides() throws {
        let url = try Self.kit().appendingPathComponent("looks/theme-vectors.json")
        let rows = try JSONDecoder().decode([Row].self, from: Data(contentsOf: url))
        XCTAssertEqual(rows.count, 48)

        for row in rows {
            let scheme = Looks.scheme(Look(rawValue: row.look)!, hue: row.hue, dark: row.dark)
            let what = "\(row.look) \(row.hue)"
            assertSame(row.ground, scheme.ground, what + " ground")
            assertSame(row.ground_end, scheme.groundEnd, what + " ground end")
            assertSame(row.ground_ink, scheme.groundInk, what + " ground ink")
            assertSame(row.ground_muted, scheme.groundMuted, what + " ground muted")
            assertSame(row.ground_accent, scheme.groundAccent, what + " ground accent")
            assertSame(row.ground_on_accent, scheme.groundOnAccent, what + " ground on accent")
            assertSame(row.bar, scheme.bar, what + " bar")
            assertSame(row.surface, scheme.surface, what + " surface")
            assertSame(row.sheet, scheme.sheet, what + " sheet")
            assertSame(row.ink, scheme.ink, what + " ink")
            assertSame(row.muted, scheme.muted, what + " muted")
            assertSame(row.line, scheme.line, what + " line")
            assertSame(row.accent, scheme.accent, what + " accent")
            assertSame(row.on_accent, scheme.onAccent, what + " on accent")
            assertSame(row.edge, scheme.edge, what + " edge")
            assertSame(row.shadow, scheme.shadow, what + " shadow")
            XCTAssertEqual(row.wash.count, scheme.wash.count)
            for (want, have) in zip(row.wash, scheme.wash) { assertSame(want, have, what + " wash") }
            XCTAssertEqual(row.strength, scheme.strength)
        }
    }

    private func readable(_ top: UInt32, on under: UInt32, least: Double = 4.5, _ what: String) {
        let solid = Looks.over(top, under)
        XCTAssertGreaterThanOrEqual(Looks.contrast(solid, under), least - 0.02, what)
    }

    func testEveryLookReadsAtEveryHue() {
        for look in Look.allCases {
            for dark in [false, true] {
                for hue in 0..<360 {
                    let scheme = Looks.scheme(look, hue: hue, dark: dark)
                    let what = "\(look) \(hue) dark \(dark)"
                    var grounds = [scheme.ground, scheme.groundEnd]
                    if scheme.wash.count > 1 {
                        // Paper under the strongest wash.
                        let laid = UInt32(scheme.strength * 255) << 24 | scheme.wash[1] & 0xFF_FFFF
                        grounds.append(Looks.over(laid, scheme.ground))
                    }
                    for ground in grounds {
                        readable(scheme.groundInk, on: ground, what)
                        readable(scheme.groundMuted, on: ground, what)
                        readable(scheme.groundAccent, on: ground, least: 3, what)
                        readable(scheme.groundInk, on: Looks.over(scheme.bar, ground), what)
                        let slip = Looks.over(scheme.surface, ground)
                        readable(scheme.ink, on: slip, what)
                        readable(scheme.muted, on: slip, what)
                        readable(scheme.accent, on: slip, what)
                    }
                    readable(scheme.groundOnAccent, on: scheme.groundAccent, what)
                    readable(scheme.onAccent, on: scheme.accent, what)
                    readable(scheme.ink, on: scheme.sheet, what)
                    readable(scheme.muted, on: scheme.sheet, what)
                    readable(scheme.accent, on: scheme.sheet, what)
                }
            }
        }
    }

    /// The package's picture of the wash is the Android resource, byte for byte. After `looks/make-wash`, copy
    /// `looks/src/main/res/drawable-nodpi/looks_wash.png` to `apple/TearoomLooks/Sources/TearoomWash/`.
    func testThePictureOfTheWashIsTheAndroidOne() throws {
        let android = try Data(contentsOf: Self.kit().appendingPathComponent("looks/src/main/res/drawable-nodpi/looks_wash.png"))
        let url = try XCTUnwrap(Wash.pictureURL)
        XCTAssertEqual(try Data(contentsOf: url), android)
    }

    func testLightGroundFollowsTheWordsOfTheGround() {
        XCTAssertTrue(Looks.scheme(.watercolour, hue: 50, dark: false).lightGround)
        XCTAssertFalse(Looks.scheme(.watercolour, hue: 50, dark: true).lightGround)
        XCTAssertFalse(Looks.scheme(.dusk, hue: 50, dark: false).lightGround)
    }

    func testTheWashIsTintedOnlyInWatercolour() {
        XCTAssertNotNil(Wash.tinted(Looks.scheme(.watercolour, hue: 50, dark: false)))
        XCTAssertNil(Wash.tinted(Looks.scheme(.paper, hue: 50, dark: false)))
    }

    /// Every fourth point of the picture of the wash, as its red, green and blue.
    private func washPoints() throws -> Set<[UInt8]> {
        let url = try Self.kit().appendingPathComponent("looks/src/main/res/drawable-nodpi/looks_wash.png")
        let source = try XCTUnwrap(CGImageSourceCreateWithURL(url as CFURL, nil))
        let picture = try XCTUnwrap(CGImageSourceCreateImageAtIndex(source, 0, nil))
        let (width, height) = (picture.width, picture.height)
        var bytes = [UInt8](repeating: 0, count: width * height * 4)
        let context = try XCTUnwrap(CGContext(
            data: &bytes, width: width, height: height, bitsPerComponent: 8, bytesPerRow: width * 4,
            space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
        ))
        context.draw(picture, in: CGRect(x: 0, y: 0, width: width, height: height))

        var points = Set<[UInt8]>()
        for y in stride(from: 0, to: height, by: 4) {
            for x in stride(from: 0, to: width, by: 4) {
                let at = (y * width + x) * 4
                points.insert(Array(bytes[at..<at + 3]))
            }
        }
        return points
    }

    /// The ground at one point of the picture, by the rows the app tints it with.
    private func painted(_ rows: [(reach: [Double], base: Double)], _ point: [UInt8]) -> UInt32 {
        let channels = rows.map { row in
            let value = zip(row.reach, point).reduce(row.base) { $0 + $1.0 * Double($1.1) / 255 }
            return UInt32((min(1, max(0, value)) * 255).rounded())
        }
        return 0xFF00_0000 | channels[0] << 16 | channels[1] << 8 | channels[2]
    }

    func testCardsAndWordsHoldOverTheWholeWash() throws {
        let points = try washPoints()

        for dark in [false, true] {
            for hue in stride(from: 0, to: 360, by: 5) {
                let scheme = Looks.scheme(.watercolour, hue: hue, dark: dark)
                let rows = Looks.washRows(scheme)
                let what = "hue \(hue) dark \(dark)"
                for ground in Set(points.map { painted(rows, $0) }) {
                    // How far a card stands out from the ground, at its weakest point.
                    XCTAssertGreaterThanOrEqual(Looks.contrast(Looks.over(scheme.surface, ground), ground), 1.2, what)
                    readable(scheme.groundMuted, on: ground, what)
                    readable(scheme.groundAccent, on: ground, least: 3, what)
                    readable(scheme.groundInk, on: Looks.over(scheme.bar, ground), what)
                }
            }
        }
    }
}

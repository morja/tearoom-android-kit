import CoreGraphics
import CoreImage
import Foundation
import TearoomLooks

/// The watercolour ground: the kit's untinted picture (`looks_wash.png`, the same bytes as the Android
/// resource), tinted from a scheme with the rows of `Looks.washRows`. Android's `Wash.tinted` does the same
/// with a colour matrix.
public enum Wash {
    /// Where the untinted picture lies in the package's resources.
    public static let pictureURL: URL? = Bundle.module.url(forResource: "looks_wash", withExtension: "png")

    /// The untinted picture, read without colour management so its channels stay the reach of each wash colour.
    public static let picture: CIImage? = pictureURL.flatMap { CIImage(contentsOf: $0, options: [.colorSpace: NSNull()]) }

    private static let context = CIContext(options: [.workingColorSpace: NSNull()])

    /// The picture tinted for `scheme` as an sRGB image; nil outside Watercolour or when Core Image fails.
    /// Drawing takes a few milliseconds, so an app keeps the result for as long as the scheme stays the same.
    public static func tinted(_ scheme: Scheme) -> CGImage? {
        guard !scheme.wash.isEmpty, let picture, let filter = CIFilter(name: "CIColorMatrix") else { return nil }

        let rows = Looks.washRows(scheme)
        filter.setValue(picture, forKey: kCIInputImageKey)
        for (row, name) in zip(rows, ["inputRVector", "inputGVector", "inputBVector"]) {
            filter.setValue(CIVector(x: row.reach[0], y: row.reach[1], z: row.reach[2], w: 0), forKey: name)
        }
        filter.setValue(CIVector(x: rows[0].base, y: rows[1].base, z: rows[2].base, w: 1), forKey: "inputBiasVector")
        filter.setValue(CIVector(x: 0, y: 0, z: 0, w: 0), forKey: "inputAVector")

        guard let output = filter.outputImage else { return nil }
        return context.createCGImage(output, from: picture.extent, format: .RGBA8, colorSpace: CGColorSpace(name: CGColorSpace.sRGB))
    }
}

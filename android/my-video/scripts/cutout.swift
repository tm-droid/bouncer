import Vision
import CoreImage
import Foundation
let ctx = CIContext()
for path in CommandLine.arguments.dropFirst() {
  let url = URL(fileURLWithPath: path), h = VNImageRequestHandler(url: url), r = VNGenerateForegroundInstanceMaskRequest()
  try h.perform([r])
  guard let o = r.results?.first else { print("none", path); continue }
  let buf = try o.generateMaskedImage(ofInstances: o.allInstances, from: h, croppedToInstancesExtent: false)
  try ctx.writePNGRepresentation(of: CIImage(cvPixelBuffer: buf), to: URL(fileURLWithPath: path.replacingOccurrences(of: ".png", with: "-cut.png")), format: .RGBA8, colorSpace: CGColorSpace(name: CGColorSpace.sRGB)!)
  print("ok", path, o.allInstances.count)
}

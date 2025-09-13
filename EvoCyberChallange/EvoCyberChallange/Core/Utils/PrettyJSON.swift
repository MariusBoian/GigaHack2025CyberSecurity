import Foundation
func prettyJSON(_ obj: Any) -> String? {
    guard JSONSerialization.isValidJSONObject(obj),
          let data = try? JSONSerialization.data(withJSONObject: obj, options: [.prettyPrinted]),
          let string = String(data: data, encoding: .utf8) else { return nil }
    return string
}

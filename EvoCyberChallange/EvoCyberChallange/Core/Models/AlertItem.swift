import Foundation
struct AlertItem: Identifiable, Hashable {
    let id: String
    let title: String
    let date: String
    let source: String
    let link: URL?
    let summary: String?
}

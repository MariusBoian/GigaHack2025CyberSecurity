import Foundation

public typealias VerdictStatus = Verdict
public struct SourceReason: Codable, Hashable {
    public let source: String
    public let detail: String
    public let link: URL?

    public init(source: String, detail: String, link: URL? = nil) {
        self.source = source
        self.detail = detail
        self.link = link
    }
}

public struct VerificationResult: Codable {
    public let verdict: Verdict
    public let reasons: [SourceReason]
    public let inspectedAt: Date

    public init(verdict: Verdict, reasons: [SourceReason], inspectedAt: Date = Date()) {
        self.verdict = verdict
        self.reasons = reasons
        self.inspectedAt = inspectedAt
    }
}

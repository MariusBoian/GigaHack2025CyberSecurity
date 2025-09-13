import Foundation
import UIKit

/// Client for your Linux gateway that fronts AnyRun (or other sandbox).
/// Contract:
///   POST /analysis/url     { "url": "<url>" }            -> { "job_id": "..." }
///   POST /analysis/hash    { "sha256": "<hash>" }        -> { "job_id": "..." }
///   POST /analysis/file    multipart/form-data (file)    -> { "job_id": "..." }
///   GET  /analysis/{id}                                 -> {
///        "status":"queued|running|done|error",
///        "verdict":"SAFE|SUSPICIOUS|MALICIOUS|UNKNOWN",
///        "score": 0-100,
///        "reasons":["..."],
///        "report_url":"https://..." (optional)
///   }
struct BackendClient {
    enum APIError: Error { case notConfigured, badStatus, decode, timeout }
    
    // MARK: Public – high-level helpers
    
    func analyzeURL(_ urlString: String) async throws -> AnalysisResult {
        guard let base = BackendConfig.baseURL else { throw APIError.notConfigured }
        // 1) submit
        let submit = try await postJSON(base.appendingPathComponent("analysis/url"),
                                        body: ["url": urlString])
        let jobId = try jobID(from: submit)
        // 2) poll
        return try await poll(base: base, jobId: jobId)
    }
    
    func analyzeHash(_ sha256: String) async throws -> AnalysisResult {
        guard let base = BackendConfig.baseURL else { throw APIError.notConfigured }
        let submit = try await postJSON(base.appendingPathComponent("analysis/hash"),
                                        body: ["sha256": sha256])
        let jobId = try jobID(from: submit)
        return try await poll(base: base, jobId: jobId)
    }
    
    func analyzeFile(_ data: Data, filename: String, mime: String?) async throws -> AnalysisResult {
        guard let base = BackendConfig.baseURL else { throw APIError.notConfigured }
        let submit = try await postMultipart(base.appendingPathComponent("analysis/file"),
                                             fileData: data, filename: filename, mime: mime ?? "application/octet-stream")
        let jobId = try jobID(from: submit)
        return try await poll(base: base, jobId: jobId)
    }
    
    // MARK: Types
    
    struct AnalysisResult: Decodable {
        let status: String         // queued|running|done|error
        let verdict: String        // SAFE|SUSPICIOUS|MALICIOUS|UNKNOWN
        let score: Int?
        let reasons: [String]?
        let report_url: String?
    }
    
    // MARK: Internals
    
    private func jobID(from data: Data) throws -> String {
        let obj = try JSONSerialization.jsonObject(with: data) as? [String: Any]
        guard let id = obj?["job_id"] as? String, !id.isEmpty else { throw APIError.decode }
        return id
    }
    
    private func poll(base: URL, jobId: String) async throws -> AnalysisResult {
        let deadline = Date().addingTimeInterval(TimeInterval(BackendConfig.maxPollSeconds))
        let checkURL = base.appendingPathComponent("analysis/\(jobId)")
        
        while Date() < deadline {
            let (data, resp) = try await URLSession.shared.data(from: checkURL)
            guard (resp as? HTTPURLResponse)?.statusCode == 200 else { throw APIError.badStatus }
            if let result = try? JSONDecoder().decode(AnalysisResult.self, from: data) {
                if result.status == "done" || result.status == "error" {
                    return result
                }
            }
            try? await Task.sleep(nanoseconds: UInt64(BackendConfig.pollIntervalSeconds) * 1_000_000_000)
        }
        throw APIError.timeout
    }
    
    private func postJSON(_ url: URL, body: [String: Any]) async throws -> Data {
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.addValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = try JSONSerialization.data(withJSONObject: body)
        let (data, resp) = try await URLSession.shared.data(for: req)
        guard (resp as? HTTPURLResponse)?.statusCode == 200 else { throw APIError.badStatus }
        return data
    }
    
    private func postMultipart(_ url: URL, fileData: Data, filename: String, mime: String) async throws -> Data {
        let boundary = "Boundary-\(UUID().uuidString)"
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.addValue("multipart/form-data; boundary=\(boundary)", forHTTPHeaderField: "Content-Type")
        
        var body = Data()
        func append(_ s: String) { body.append(Data(s.utf8)) }
        
        append("--\(boundary)\r\n")
        append("Content-Disposition: form-data; name=\"file\"; filename=\"\(filename)\"\r\n")
        append("Content-Type: \(mime)\r\n\r\n")
        body.append(fileData)
        append("\r\n--\(boundary)--\r\n")
        
        req.httpBody = body
        let (data, resp) = try await URLSession.shared.data(for: req)
        guard (resp as? HTTPURLResponse)?.statusCode == 200 else { throw APIError.badStatus }
        return data
    }
}

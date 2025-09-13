import Foundation

enum DemoData {
    static let alerts: [AlertItem] = [
        .init(id: "stisc-1001",
              title: "Vulnerabilitate critică în bibliotecă X (CVE-2025-1234) – actualizați",
              date: "2025-09-10",
              source: "stisc.gov.md",
              link: URL(string: "https://stisc.gov.md/ro/alerte"),
              summary: "Afectează versiunile < 2.1.8. Recomandăm actualizarea imediată."),
        .init(id: "cyb-2003",
              title: "Campanie phishing – facturi false în numele instituțiilor publice",
              date: "2025-09-09",
              source: "cybercore.gov.md",
              link: URL(string: "https://cyberevent.gov.md"),
              summary: "E-mailuri cu atașamente .html/.iso. Nu deschideți și raportați incidentul."),
        .init(id: "stisc-1002",
              title: "Exploatare activă a serviciilor expuse RDP",
              date: "2025-09-08",
              source: "stisc.gov.md",
              link: URL(string: "https://stisc.gov.md/ro/alerte"),
              summary: "Activați MFA, restricționați accesul și verificați jurnalele de autentificare.")
    ]

    /// Helpful sample URLs for quick tests in the Verify screen.
    static let sampleURLs: [String] = [
        "https://www.gov.md/",
        "http://login-secure-verify.example.zip/pay",
        "https://example.com/very/long/path/with/many/params?foo=bar&one=two&super=longparam_abcdefghijklmnopqrstuvwxyz",
        "https://stisc.gov.md/ro/alerte",
        "https://bit.ly/xyz" // shortener/suspicious flavor
    ]

    /// Map of fake file SHA-256 → verdict for demos.
    static let sampleFileVerdicts: [String: Verdict] = [
        "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa": .safe,
        "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb": .suspicious,
        "cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc": .malicious
    ]
}

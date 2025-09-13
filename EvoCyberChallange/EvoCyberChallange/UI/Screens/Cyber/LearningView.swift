import SwiftUI

// MARK: - Learning hub

struct LearningView: View {
    struct Module: Identifiable, Hashable {
        let id = UUID()
        let title: String
        let tag: String
    }

    // Available modules
    private let modules: [Module] = [
        .init(title: "Noțiuni de bază phishing", tag: "phishing"),
        .init(title: "Parole & MFA", tag: "mfa"),
        .init(title: "WPA3 și rețele Wi-Fi", tag: "wifi")
    ]

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.bg.ignoresSafeArea()

                VStack(alignment: .leading, spacing: 16) {
                    Text("MODULE DISPONIBILE")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .padding(.horizontal)

                    ForEach(modules) { m in
                        NavigationLink {
                            QuizView(topic: m.tag, title: m.title)
                        } label: {
                            HStack(spacing: 12) {
                                Image(systemName: "graduationcap.fill").font(.title3)
                                Text(m.title).font(.headline)
                                Spacer()
                                Image(systemName: "chevron.right").opacity(0.6)
                            }
                            .padding()
                            .background(RoundedRectangle(cornerRadius: 18).fill(AppTheme.tileA))
                            .overlay(RoundedRectangle(cornerRadius: 18).stroke(AppTheme.stroke, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                        .padding(.horizontal)
                    }

                    Spacer(minLength: 12)
                }
            }
            .navigationTitle("Învățare")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

// MARK: - Quiz models

struct QuizQuestion: Identifiable, Hashable {
    let id = UUID()
    let text: String
    let answers: [String]
    let correct: Int
    let explanation: String?
}

enum QuizBank {
    static func questions(for topic: String) -> [QuizQuestion] {
        switch topic {
        case "phishing":
            return [
                .init(text: "Care e un indiciu comun de phishing într-un e-mail?",
                      answers: ["Salut formal și logo corect", "Link scurtat + urgență pentru a acționa", "Semnătură completă a instituției"],
                      correct: 1,
                      explanation: "Phishingul folosește presiunea timpului și linkuri mascate pentru a te face să dai click."),
                .init(text: "Ce verifici prima dată la un link?",
                      answers: ["Dacă e lung", "Dacă începe cu https://", "Dacă are emoji"],
                      correct: 1,
                      explanation: "HTTPS nu garantează siguranța, dar absența lui este un semnal rău."),
                .init(text: "Atașamentele .html, .iso primite din senin sunt…",
                      answers: ["De preferat", "Benigne", "Suspicioase"],
                      correct: 2,
                      explanation: "Aceste extensii sunt des folosite în campanii de phishing/malware."),
                .init(text: "Dacă primești un e-mail ‘de la bancă’ ce cere date personale…",
                      answers: ["Răspunzi rapid ca să eviți blocarea", "Suni pe numărul oficial al băncii", "Trimiți datele doar dacă e https://"],
                      correct: 1,
                      explanation: "Validează independent — folosește numărul de pe site/aplicația oficială.")
            ]
        case "mfa":
            return [
                .init(text: "Cel mai puternic factor pentru autentificare este…",
                      answers: ["SMS", "Aplicație TOTP (ex. Authy)", "Cheie hardware (FIDO2)"],
                      correct: 2,
                      explanation: "Cheile hardware rezistă la phishing; TOTP e ok; SMS e cel mai slab."),
                .init(text: "Parola puternică înseamnă…",
                      answers: ["8 caractere, fără spații", "Fraze lungi, unice, manager de parole", "Să o știi pe de rost și atât"],
                      correct: 1,
                      explanation: "Folosirea unui manager de parole + fraze lungi unice e standardul recomandat."),
                .init(text: "Unde e critic să activezi MFA?",
                      answers: ["Rețele sociale doar", "E-mail principal și conturi financiare", "Doar la serviciu"],
                      correct: 1,
                      explanation: "E-mailul îți recuperează alte conturi; activează MFA oriunde există opțiunea.")
            ]
        case "wifi":
            return [
                .init(text: "Ce înseamnă WPA3?",
                      answers: ["Versiune nouă Wi-Fi mai sigură", "Un tip de router", "Un VPN special"],
                      correct: 0,
                      explanation: "WPA3 îmbunătățește negocierea cheilor și protecția parolei."),
                .init(text: "Rețelele publice deschise sunt…",
                      answers: ["Sigur de folosit pentru banking", "Riscante; folosește HTTPS/VPN", "Echivalente cu date mobile"],
                      correct: 1,
                      explanation: "Asumă-te ca „observabil”; evită tranzacții sensibile fără VPN."),
                .init(text: "‘Parola’ Wi-Fi de 8 caractere simple este…",
                      answers: ["Ok dacă nu e comună", "Prea slabă", "Imposibil de ghicit"],
                      correct: 1,
                      explanation: "Folosește parole lungi (minim 12–16) greu de ghicit.")
            ]
        default:
            return []
        }
    }
}

// MARK: - Quiz view

struct QuizView: View {
    let topic: String
    let title: String

    @State private var index: Int = 0
    @State private var selected: Int? = nil
    @State private var correctCount: Int = 0
    @State private var showResult: Bool = false
    @State private var showFeedback: Bool = false
    @State private var wasCorrect: Bool = false

    private var questions: [QuizQuestion] { QuizBank.questions(for: topic) }
    private var total: Int { max(questions.count, 1) }

    var body: some View {
        ZStack {
            AppTheme.bg.ignoresSafeArea()

            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    Text(title).font(.title2.bold())
                    Spacer()
                    Text("Întrebarea \(index + 1)/\(total)")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }

                if index < questions.count {
                    let q = questions[index]

                    VStack(alignment: .leading, spacing: 12) {
                        Text(q.text).font(.headline)

                        ForEach(q.answers.indices, id: \.self) { i in
                            AnswerRow(
                                text: q.answers[i],
                                isSelected: selected == i,
                                state: showFeedback ? stateForAnswer(i, correct: q.correct) : .neutral
                            )
                            .onTapGesture { if !showFeedback { selected = i } }
                        }

                        HStack {
                            Button {
                                guard let s = selected else { return }
                                wasCorrect = (s == q.correct)
                                if wasCorrect { correctCount += 1 }
                                showFeedback = true
                            } label: {
                                Label("Verifică răspunsul", systemImage: "checkmark.circle")
                            }
                            .buttonStyle(PrimaryButtonStyle())
                            .disabled(selected == nil || showFeedback)

                            if showFeedback {
                                Button {
                                    nextQuestionOrFinish()
                                } label: {
                                    Label(index == questions.count - 1 ? "Finalizare" : "Continuă",
                                          systemImage: "arrow.right.circle")
                                }
                                .buttonStyle(PrimaryButtonStyle())
                            }
                        }

                        if showFeedback, let expl = q.explanation, !expl.isEmpty {
                            Text((wasCorrect ? "Corect: " : "Explicație: ") + expl)
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                                .padding(.top, 4)
                        }
                    }
                    .padding()
                    .background(RoundedRectangle(cornerRadius: 16).fill(AppTheme.tileA))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppTheme.stroke, lineWidth: 1))
                }

                Spacer(minLength: 10)
            }
            .padding()
        }
        .navigationTitle("Quiz")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showResult) {
            QuizResultView(score: correctCount, total: total) {
                // Restart callback
                index = 0
                selected = nil
                correctCount = 0
                showFeedback = false
                showResult = false
            }
            .presentationDetents([.medium, .large])
        }
    }

    private func nextQuestionOrFinish() {
        if index + 1 < questions.count {
            index += 1
            selected = nil
            showFeedback = false
        } else {
            showResult = true
        }
    }

    private func stateForAnswer(_ i: Int, correct: Int) -> AnswerRow.State {
        if i == correct { return .correct }
        if i == selected { return .wrong }
        return .neutral
    }
}

// MARK: - Answer row component

private struct AnswerRow: View {
    enum State { case neutral, correct, wrong }
    let text: String
    let isSelected: Bool
    let state: State

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            Image(systemName: iconName)
                .foregroundStyle(iconColor)
                .font(.callout)
            Text(text).frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding()
        .background(RoundedRectangle(cornerRadius: 12).fill(AppTheme.tileA))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(borderColor, lineWidth: 1))
        .opacity(state == .neutral && !isSelected ? 0.95 : 1)
    }

    private var borderColor: Color {
        switch state {
        case .neutral: return isSelected ? .white.opacity(0.6) : AppTheme.stroke
        case .correct: return AppTheme.safe
        case .wrong:   return AppTheme.danger
        }
    }
    private var iconName: String {
        switch state {
        case .neutral: return isSelected ? "circle.inset.filled" : "circle"
        case .correct: return "checkmark.circle.fill"
        case .wrong:   return "xmark.circle.fill"
        }
    }
    private var iconColor: Color {
        switch state {
        case .neutral: return .white.opacity(isSelected ? 0.9 : 0.5)
        case .correct: return AppTheme.safe
        case .wrong:   return AppTheme.danger
        }
    }
}

// MARK: - Result sheet

private struct QuizResultView: View {
    let score: Int
    let total: Int
    var onRestart: () -> Void

    private var percent: Int {
        guard total > 0 else { return 0 }
        return Int((Double(score) / Double(total)) * 100.0 + 0.5)
    }

    private var message: String {
        if percent < 50 {
            return "Încearcă din nou 🙂"
        } else {
            return "Felicitări! Ai reușit 👏"
        }
    }

    var body: some View {
        ZStack {
            AppTheme.bg.ignoresSafeArea()
            VStack(spacing: 16) {
                Text("Rezultat").font(.title2.bold())
                Text("\(score) / \(total) • \(percent)%")
                    .font(.title3)
                    .foregroundStyle(.secondary)

                Text(message).font(.headline)

                HStack(spacing: 12) {
                    Button {
                        onRestart()
                    } label: {
                        Label("Reia testul", systemImage: "arrow.clockwise.circle")
                    }
                    .buttonStyle(PrimaryButtonStyle())

                    Button {
                        // dismiss sheet by calling restart + no reset of score
                        onRestart()
                    } label: {
                        Label("Gata", systemImage: "checkmark.circle")
                    }
                    .buttonStyle(PrimaryButtonStyle())
                }

                Spacer()
            }
            .padding()
        }
    }
}

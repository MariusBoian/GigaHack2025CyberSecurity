import SwiftUI
struct ProfileView: View {
    var body: some View {
        ZStack {
            AppTheme.bg.ignoresSafeArea()
            List {
                Section {
                    Button("Autentificare  →") {}
                        .frame(maxWidth: .infinity, alignment: .leading)
                } header: {
                    Text("Salut 👋").foregroundStyle(AppTheme.text)
                }

                Section {
                    Row("Notificări și mesaje", "envelope.fill")
                    Row("Cardurile mele", "creditcard.fill")
                    Row("Contactele mele", "at.circle.fill")
                    Row("Conturi recepționare plăți", "arrow.down.circle.fill")
                    Row("Setări", "gearshape.fill")
                    Row("Securitate și confidențialitate", "lock.shield")
                    Row("Întrebări frecvente", "questionmark.circle")
                    Row("Raportează o problemă", "exclamationmark.triangle.fill")
                }
            }
            .scrollContentBackground(.hidden)
        }
    }
    private func Row(_ title: String, _ icon: String) -> some View {
        HStack { Image(systemName: icon); Text(title) }
    }
}

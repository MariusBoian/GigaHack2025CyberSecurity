import SwiftUI

/// A UITextView-backed editor with transparent background, perfect for dark cards.
struct ThemedTextEditor: UIViewRepresentable {
    @Binding var text: String

    func makeUIView(context: Context) -> UITextView {
        let v = UITextView()
        v.isEditable = true
        v.isScrollEnabled = true
        v.backgroundColor = .clear              // ✅ no white fill
        v.textColor = .label
        v.font = UIFont.preferredFont(forTextStyle: .body)
        v.textContainerInset = UIEdgeInsets(top: 8, left: 6, bottom: 8, right: 6)
        v.delegate = context.coordinator
        return v
    }

    func updateUIView(_ uiView: UITextView, context: Context) {
        if uiView.text != text { uiView.text = text }
    }

    func makeCoordinator() -> Coord { Coord(self) }

    final class Coord: NSObject, UITextViewDelegate {
        var parent: ThemedTextEditor
        init(_ p: ThemedTextEditor) { parent = p }
        func textViewDidChange(_ textView: UITextView) { parent.text = textView.text }
    }
}

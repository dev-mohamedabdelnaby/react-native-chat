import SwiftUI

/// The thread. Phase 0: text rows only, so the native pipeline can be verified end to end.
struct ChatList: View {
  let messages: [ChatMessage]

  var body: some View {
    ScrollView {
      LazyVStack(alignment: .leading, spacing: 8) {
        ForEach(messages) { message in
          Text(message.text)
            .frame(maxWidth: .infinity, alignment: message.mine ? .trailing : .leading)
        }
      }
      .padding()
    }
  }
}

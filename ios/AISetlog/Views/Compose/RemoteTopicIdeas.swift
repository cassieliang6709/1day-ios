import SwiftUI

struct RemoteTopicIdeas: View {
    let topics: [RemoteConfig.Topic]
    let onPick: (RemoteConfig.Topic.Words) -> Void

    private var chinese: Bool { Strings.lang == .chinese }

    var body: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                ForEach(topics) { topic in
                    let words = topic.words(chinese: chinese)
                    Button(words.title) { onPick(words) }
                        .buttonStyle(PillButtonStyle(filled: false))
                        .accessibilityIdentifier("topic-idea-\(topic.id)")
                }
            }
            .padding(.vertical, 2)
        }
        .scrollIndicators(.hidden)
        .listRowBackground(Color.clear)
        .listRowInsets(EdgeInsets())
    }
}

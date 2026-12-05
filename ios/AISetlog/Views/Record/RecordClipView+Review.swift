import SwiftUI
import AVFoundation

extension RecordClipView {
    func reviewView(_ url: URL) -> some View {
        VStack(spacing: 10) {
            topBar
            Spacer(minLength: 0)

            CameraShell(
                name: myName,
                momentTitle: stampedMomentTitle,
                day: day,
                momentCount: momentCount,
                mode: .review,
                timestamp: recorder.recordedAt,
                overlayText: overlayTextFocused ? nil : trimmedOverlayText,
                clipSeconds: clipSeconds,
                showsPrompt: showsPrompt,
                aspectRatio: measuredReviewAspect
                    ?? recorder.cameraStyle.aspectRatio(for: reviewOrientation)
                    ?? reviewOrientation.aspectRatio,
                showsDate: recorder.cameraStyle == .standard
            ) {
                ZStack {
                    LoopingClipPlayer(url: url)
                    CaptionOverlayEditor(text: $overlayText, isFocused: $overlayTextFocused)
                }
            }
            .layoutPriority(1)
            .task(id: url) {
                let aspect = await ClipGeometry.aspect(of: url)
                guard !Task.isCancelled else { return }
                measuredReviewAspect = aspect
            }
            .accessibilityElement(children: .contain)
            .accessibilityIdentifier("capture-review-frame")
            .gesture(
                DragGesture(minimumDistance: 30).onEnded { value in
                    if value.translation.width < -80, abs(value.translation.height) < 80 {
                        discardTake()
                    }
                })

            Spacer(minLength: 0)
            if isFreeform { RoomSendList(rooms: sendableRooms, picked: $sendTo) }

            HStack(spacing: OneDay.Space.m) {
                Button {
                    recorder.retake()
                    ringProgress = 0
                } label: {
                    Label(Strings.retake, systemImage: "arrow.counterclockwise")
                }
                .buttonStyle(.tool)
                .accessibilityIdentifier("camera-retake")

                Button {
                    if isFreeform {
                        finishFreeTake()
                    } else {
                        onSave(url, trimmedOverlayText)
                        dismiss()
                    }
                } label: {
                    Label(Strings.done, systemImage: "checkmark")
                        .lineLimit(1)
                }
                .buttonStyle(.primaryAction)
            }
        }
        .padding(.horizontal, 12)
        .padding(.top, 8)
        .padding(.bottom, bottomInset)
        .ignoresSafeArea(.keyboard, edges: .bottom)
        .sheet(isPresented: $showSavePicker) {
            ClipFilingSheet(candidates: filingCandidates) { chosen in
                file(url, to: chosen)
            }
        }
        .confirmationDialog(
            Strings.noPlaceYet,
            isPresented: $showNoPlaceExits,
            titleVisibility: .visible
        ) {
            Button(Strings.saveAsDraft) { keepAsDraft() }
        } message: {
            Text(noPlaceMessage)
        }
    }

    private var noPlaceMessage: String {
        store.challenges.isEmpty
            ? Strings.makePlanFirst
            : Strings.noMatchingPlan(filingOrientation)
    }

    var sendableRooms: [Challenge] {
        ClipFiling.rooms(in: store.challenges)
            .sorted { $0.startDate > $1.startDate }
    }

    private var filingCandidates: [Challenge] {
        ClipFiling.candidates(in: store.challenges)
    }

    private func file(_ url: URL, to challenges: [Challenge]) {
        var landed = 0
        var failed = 0
        var lastTitle = ""

        for challenge in challenges {
            guard let day = ClipFiling.targetDay(in: challenge) else { continue }
            let saved = store.saveClip(
                from: url, day: day, challengeID: challenge.id,
                overlayText: trimmedOverlayText)
            guard saved else {
                failed += 1
                continue
            }
            landed += 1
            lastTitle = ChallengePresenter(challenge: challenge).displayTitle
        }

        guard landed > 0 else {
            showToast(failed > 0 ? Strings.draftArchiveFailed : Strings.storyIsFull)
            return
        }

        recorder.retake()
        ringProgress = 0
        overlayText = ""
        showToast(landed == 1 ? Strings.filedTo(lastTitle) : Strings.filedToCount(landed))
    }

    var unavailableView: some View {
        VStack(spacing: 18) {
            topBar
            Spacer()
            Image(systemName: "video.slash")
                .font(.largeTitle)
                .foregroundStyle(.secondary)

            if cameraAccessDenied {
                Text(Strings.cameraDeniedTitle)
                    .font(.headline)
                Button(Strings.openSettings) {
                    guard let url = URL(string: UIApplication.openSettingsURLString)
                    else { return }
                    UIApplication.shared.open(url)
                }
                .buttonStyle(.borderedProminent)
                .tint(Color.oneDayBrand)
            } else {
                Text(Strings.cameraUnavailable)
                    .font(.headline)
                Button(Strings.retryCamera) {
                    Task { await recorder.configure() }
                }
                .buttonStyle(.borderedProminent)
                .tint(Color.oneDayBrand)
            }
            #if DEBUG
            if DemoEntries.areEnabled {
                CaptionEditor(text: $overlayText, isFocused: $overlayTextFocused)
                Button(Strings.useDemoClip(localizedMomentTitle)) {
                    Task {
                        guard
                            let demo = await DemoClipFactory.makeClip(
                                moment: day,
                                label: localizedMomentTitle,
                                author: myName,
                                seconds: clipSeconds,
                                orientation: effectiveOrientation)
                        else { return }
                        if isFreeform {
                            recorder.acceptDemoClip(demo)
                        } else {
                            onSave(demo, trimmedOverlayText)
                            dismiss()
                        }
                    }
                }
                .buttonStyle(.borderedProminent)
                .tint(Color.oneDayBrand)
            }
            #endif
            Spacer()
        }
        .padding(.horizontal, 18)
        .padding(.top, 14)
        .padding(.bottom, 18)
    }

    var loadingView: some View {
        VStack(spacing: 18) {
            topBar
            Spacer()
            ProgressView()
                .controlSize(.large)
                .tint(.cyan)
            Spacer()
        }
        .padding(.horizontal, 18)
        .padding(.top, 14)
        .padding(.bottom, 18)
    }
}

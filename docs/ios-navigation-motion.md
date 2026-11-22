# Native navigation motion

The reference is the local iOS 27.0 simulator runtime, build `24A434`, arm64.
UIKitCore was inspected with IDA Professional 9.4 / Hex-Rays through IDA Pro MCP.
Addresses below are image virtual addresses without ASLR. Local research files
are in the ignored workspace directory `.local-research/ios/navigation/ida/`;
no Apple binaries are distributed here.

## Body geometry

`_UINavigationParallaxTransition` constructs separate foreground, underlay and
dimming containers. Its ordinary transition has no gap between pages.

| Native entry | Result |
| --- | --- |
| `parallaxOffset`, `0x1c40fa1a0` | `round(containerWidth * 0.7)` in ordinary navigation. |
| Geometry block, `0x1c40fb640` | The underlay displacement is the remaining `width - parallaxOffset`, approximately 30% of the width. The foreground travels the full width. RTL reverses signs. |
| `gapBetweenViews`, `0x1c40fa188` | Zero outside the alternate custom-container path. |
| `_UIParallaxDimmingView.initWithFrame:overrideDimmingColor:`, `0x1c40fe0dc` | Black with alpha `0.1`, loaded from `0x1c5717f68`. `backgroundDimmingAmount` scales its alpha. |
| `_UIParallaxTransitionCardView.updateProperties`, `0x1c54ab854` | Rounded cards derive all four corners from their enclosing window. The source is not a one-sided MIUI corner clip. |

The independent UIKit probe on a disposable iPhone 18 Pro simulator confirmed
`402x874 pt @3`: foreground `402 -> 0`, underlay `0 -> -121 pt`, with no scale or
size change. Forced RTL reverses both translations. The card's observed corner
radius is zero; its black shadow has opacity `0.04`, radius `12 pt`, and offset
`(0,-3) pt`. On Android, the exposed foreground edge follows the actual device
window: each physical corner radius comes from `WindowInsets.getRoundedCorner`,
converted from pixels to dp. The shadow uses the same continuous corner shape.
Physical corners retain their positions in RTL. This adapts the native enclosing
window behavior to the user's device instead of hardcoding the simulator's zero.

Repeated warm pop measurements take approximately `0.49-0.50 s` from willShow to
didShow, despite the `0.35 s` coordinator declaration. Ordinary motion uses the
physical spring until it settles, without normalizing or truncating it at 350 ms.
The 159-frame capture, warm repeat, RTL repeat and probe sources are retained in
`.local-research/ios/navigation/probe/`. Underlay displacement agrees with the measured
foreground coverage within `0.133 pt`; dimming opacity differs by less than
`0.004` including endpoint snapping. Interactive release was analyzed in IDA;
these runtime captures cover noninteractive push/pop.

For logical forward progress `p`, foreground x is `(1-p)*width` and underlay x is
`-p*(width-round(width*0.7))`. Pop reverses this relationship. The underlay is
dimmed proportionally to its covered state. Headers retain their independently
anchored glass groups and the existing native header morph tracks.

## Springs and coordinator duration

`_UIFluidParallaxTransitionSettings.setDefaultValues` (`0x1c541106c`, implementation
`0x1c5410f44`) configures:

| Channel | Damping ratio | Response |
| --- | ---: | ---: |
| Noninteractive | 1 | 0.3 s |
| Interactive release | 0.85 | 0.3 s |
| Interactive tracking | 0.85 | 0.08 s |

The noninteractive retarget impulse is `0.02`. `tracksImmediatelyWithoutSpring`
defaults to false. Rubber-band extent is `0.5`. The edge-flick boost is `4.25`,
with a normalized velocity threshold of `1.5` widths/second.

The default sliding coordinator duration (`0x1c40fa124`, storage
`0x22e89d9a0`) is `0.35 s`. This is a coordinator parameter, not the response
or a command to truncate every spring at 350 milliseconds. Spring response uses
`omega = 2*pi/response`, stiffness `omega^2` with unit mass.

## Interactive completion

`_UINavigationInteractiveTransitionBase._updateStatistics:firstSample:finalSample:`
(`0x1c4c3b0b0`) samples position and velocity normalized by container width. It
retains a three-sample rolling average of velocity and acceleration. Successive
acceleration changes are limited to 5 normalized units. Samples closer than 1 ms
are ignored; below 10 ms a changed position is required.

`popGesture:withRemainingDuration:shouldPopWithVelocity:` (`0x1c4c3b46c`) projects:

```text
projected = progress + duration*averageVelocity
                     + 0.5*duration^2*averageAcceleration
complete if projected > min(187.5 / widthInPoints, 0.5)
```

This branch requires at least three samples and an active drag. Shorter gestures
fall back to the direction of average velocity. The special boost belongs to an
eligible edge flick, not an arbitrary full-page pan.

## Gesture ownership

The native `_UIParallaxTransitionPanGestureRecognizer` dynamically coordinates
with scroll views, swipe actions and other recognizers (`0x1c40f9ab0`). A page
pan therefore cannot take every horizontal move before child controls see it.

Glasmio supplies a shared exclusion registry in `glasmio-core`. Interactive
controls register live window-space bounds; application-owned pagers, charts and
embedded views can use `Modifier.swipeBackExcluded()`. Ordinary clickable rows
remain valid places to start a page swipe. Ownership is decided for each pointer
sequence and does not transfer back to navigation after a child drag begins.

The page host observes child movement consumption before claiming a pan. A
consumed cancellation release, multiple pointers, a long press, wrong-direction
or vertical intent, and a changed navigation entry cancel that sequence. Normal
release includes the final pointer sample before evaluating completion.

## Programmatic interruption

Back during an entering page retains the existing A-to-B transition and seeks
its physical position back to zero before completing at A. A normal transition
retarget would continue the old push's initial-value animation while building
the pop. The reversal instead uses the existing interrupted-push settling path
with zero release velocity. Its header frame remains A-to-B/Push with a
`Canceling` phase, so the source owns interaction and the shared clock continues
to describe the same physical track in reverse. Other retargets check both the
current and target scenes before considering a transition finished.
`NavigationClockTest.headerAndSystemBackReverseAnEnteringPage` covers the header
action, ordinary system Back, and an immediately committed system gesture during
entry, including same-clock position continuity and completion of all three.

The sample keeps its bottom navigation composed when the Search route first
becomes active, including the frame where search progress is still zero. Its
opacity and scale follow the shared search clock. The compact-navigation demo
uses the same `.0001` normalized spring threshold as the scroll driver. With
the old `.01` default, a 320-to-48 dp morph stopped with a 2.66 dp width error;
the tighter threshold reduces that endpoint correction to 0.027 dp. The
[Compose spring probe](../.local-research/navigation-20261115/SpringEndpointProbe.java)
and [numeric results](../.local-research/navigation-20261115/spring-endpoints.txt)
record this adapter precision check; they are not device frame measurements.

The compact surface also bounds its material geometry to the same progress as
its measured capsule, selected content, and hit surface. Extrapolating raw
normalized spring progress beyond one magnifies a 1.5% overtravel into a
43.9-by-47.8 dp ellipse instead of the intended 48 dp circle; negative overtravel
extends the expanded bar's trailing edge. The driver keeps its spring timing,
while the shape and adjacent search control remain inside their endpoints.
[Follow-up evidence](../.local-research/followup-20261115/navigation/README.md)
contains the geometry probe and real-interaction frame tests.

Quickly returning to a previously selected tab can produce less additional
movement because the lens retains its native minimum 220 ms lifted lifetime.
`NavigationFeedbackFrameTest` checks that a second real press retains a visibly
lifted lens instead of requiring a redundant second enlargement. Sample header
entries initialize their scroll state as uncollapsed, matching the initial large
title until the body publishes its own scroll owner; a missing scroll owner in
the generic scaffold continues to mean an always-visible compact title.

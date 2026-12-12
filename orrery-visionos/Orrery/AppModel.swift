import Observation

@MainActor
@Observable
final class AppModel {
    var planet = Planet.earth
    var isSpinning = true
    var comparesWithEarth = false
    private(set) var stars = Stars.hidden

    /// Opening and closing the starfield takes a moment, and only the system knows when it's done.
    enum Stars { case hidden, changing, shown }

    var canCompare: Bool { planet != .earth }
    var isComparing: Bool { comparesWithEarth && canCompare }

    func starsWillChange() { stars = .changing }

    /// The user can also leave with the Digital Crown, so this follows what is really on show.
    func starsAre(shown: Bool) { stars = shown ? .shown : .hidden }
}

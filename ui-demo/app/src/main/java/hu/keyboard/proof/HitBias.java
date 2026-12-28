// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

/**
 * Predictive touch areas: the keys look the same, but a likely next letter reaches a little way
 * into an unlikely neighbour. The reach is capped, so the middle of every key always types it and
 * names or slang stay easy to enter.
 */
final class HitBias {
  /** The furthest a key can reach, as a share of the neighbour's width. */
  static final float REACH = .28f;
  /** A letter this likely already gets the full reach. */
  private static final float LIKELY = .25f;

  private HitBias() {}

  /** How far past the shared edge the other key reaches into the touched one. */
  static float reach(float width, float touched, float other) {
    float lead = Math.min(1, other / LIKELY) - Math.min(1, touched / LIKELY);
    return lead > 0 ? width * REACH * lead : 0;
  }
}

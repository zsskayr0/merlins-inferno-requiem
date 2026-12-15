package dev.zsskayr.merlins_inferno.client.pose;

/** A model part that can be bent at a joint. Every {@code ModelPart} is one, through {@code ModelPartBendMixin}. */
public interface Bendable {
    /** Radians about x; 0 draws the part as it is. */
    float merlins_inferno$bend();

    /** The joint's height in the part's own pixels. */
    float merlins_inferno$joint();

    void merlins_inferno$bend(float radians, float joint);
}

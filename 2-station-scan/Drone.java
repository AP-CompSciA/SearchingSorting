/** A repair drone, used in Mission 7. Read it, but do not edit it. */
public class Drone {
    private int battery;

    public Drone(int battery) {
        this.battery = battery;
    }

    /** Returns the battery level, from 0 to 100. */
    public int getBattery() {
        return battery;
    }

    /** Fills the battery to 100. */
    public void recharge() {
        battery = 100;
    }
}

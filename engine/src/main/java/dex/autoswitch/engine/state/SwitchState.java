package dex.autoswitch.engine.state;

public class SwitchState {
    private int prevSlot;
    private boolean awaitingSwitchback;
    private boolean preventBlockAttack;
    private boolean doOffhandSwitch;
    private int backpackSlot = -1;

    public void reset() {
        backpackSlot = -1;
        prevSlot = 0;
        awaitingSwitchback = false;
        preventBlockAttack = false;
        doOffhandSwitch = false;
    }

    /**
     * @return the virtual slot whose tool was swapped into the hand and has to be swapped back, or {@code -1}
     */
    public int backpackSlot() {
        return backpackSlot;
    }

    public void setBackpackSlot(int backpackSlot) {
        this.backpackSlot = backpackSlot;
    }

    public int getPrevSlot() {
        return prevSlot;
    }

    public void setPrevSlot(int prevSlot) {
        if (!awaitingSwitchback) {
            awaitingSwitchback = true;
            this.prevSlot = prevSlot;
        }
    }

    public boolean awaitingSwitchback() {
        return awaitingSwitchback;
    }

    public void setAwaitingSwitchback(boolean awaitingSwitchback) {
        this.awaitingSwitchback = awaitingSwitchback;
    }

    public boolean preventBlockAttack() {
        return preventBlockAttack;
    }

    public void setPreventBlockAttack(boolean preventBlockAttack) {
        this.preventBlockAttack = preventBlockAttack;
    }

    public boolean doOffhandSwitch() {
        return doOffhandSwitch;
    }

    public void setDoOffhandSwitch(boolean doOffhandSwitch) {
        this.doOffhandSwitch = doOffhandSwitch;
    }
}

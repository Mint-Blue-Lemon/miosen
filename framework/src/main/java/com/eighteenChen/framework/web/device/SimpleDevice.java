package com.eighteenChen.framework.web.device;

public class SimpleDevice implements Device {

    private final boolean mobile;
    private final boolean tablet;

    public SimpleDevice(boolean mobile, boolean tablet) {
        this.mobile = mobile;
        this.tablet = tablet;
    }

    @Override
    public boolean isMobile() {
        return mobile;
    }

    @Override
    public boolean isTablet() {
        return tablet;
    }

    @Override
    public boolean isNormal() {
        return !mobile && !tablet;
    }
}

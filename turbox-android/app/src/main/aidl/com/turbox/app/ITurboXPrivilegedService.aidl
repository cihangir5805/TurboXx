package com.turbox.app;

interface ITurboXPrivilegedService {
    void destroy();
    int getUid();
    String runReadOnlyShell(String command);
    String getForegroundPackage();
    String sampleFrameStats(String packageName);
    boolean setGameMode(String packageName, String mode);
    boolean forceStopPackage(String packageName);
}

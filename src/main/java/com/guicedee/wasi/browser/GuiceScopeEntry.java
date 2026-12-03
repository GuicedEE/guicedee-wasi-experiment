package com.guicedee.wasi.browser;

import com.guicedee.wasi.experiment.GuiceScopeProbe;

/** Browser entry point kept outside the reflective application model. */
public final class GuiceScopeEntry {
    public static void main(String[] args) throws Throwable {
        GuiceScopeProbe.verifyProvidersAndSingletons();
        System.out.println("BROWSER_GUICE_PROVIDERS_SINGLETON_OK");
        GuiceScopeProbe.verifyScopeLifecycle();
        System.out.println("BROWSER_GUICE_SCOPE_LIFECYCLE_OK");
        GuiceScopeProbe.verifyProvisionFailures();
        System.out.println("BROWSER_GUICE_PROVISION_FAILURES_OK");
        GuiceScopeProbe.verifySynchronousCleanup();
        System.out.println("BROWSER_GUICE_CLEANUP_RECOVERY_OK");
    }
}

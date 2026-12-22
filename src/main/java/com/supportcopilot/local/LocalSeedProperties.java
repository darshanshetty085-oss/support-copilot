package com.supportcopilot.local;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Config for demo accounts and demo data in the local profile only.
 * Change or disable the seed with the app.local.seed.* properties.
 */
@ConfigurationProperties(prefix = "app.local.seed")
public class LocalSeedProperties {

    private boolean enabled = true;

    private String adminEmail = "admin@demo.local";
    private String adminPassword = "demo12345";
    private String adminDisplayName = "Demo Admin";
    private String adminCompany = "Demo Company";

    private String agentEmail = "agent@demo.local";
    private String agentPassword = "demo12345";
    private String agentDisplayName = "Demo Agent";
    private String agentCompany = "Demo Company";

    private String demoCustomerEmail = "customer@demo.local";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getAdminEmail() {
        return adminEmail;
    }

    public void setAdminEmail(String adminEmail) {
        this.adminEmail = adminEmail;
    }

    public String getAdminPassword() {
        return adminPassword;
    }

    public void setAdminPassword(String adminPassword) {
        this.adminPassword = adminPassword;
    }

    public String getAdminDisplayName() {
        return adminDisplayName;
    }

    public void setAdminDisplayName(String adminDisplayName) {
        this.adminDisplayName = adminDisplayName;
    }

    public String getAdminCompany() {
        return adminCompany;
    }

    public void setAdminCompany(String adminCompany) {
        this.adminCompany = adminCompany;
    }

    public String getAgentEmail() {
        return agentEmail;
    }

    public void setAgentEmail(String agentEmail) {
        this.agentEmail = agentEmail;
    }

    public String getAgentPassword() {
        return agentPassword;
    }

    public void setAgentPassword(String agentPassword) {
        this.agentPassword = agentPassword;
    }

    public String getAgentDisplayName() {
        return agentDisplayName;
    }

    public void setAgentDisplayName(String agentDisplayName) {
        this.agentDisplayName = agentDisplayName;
    }

    public String getAgentCompany() {
        return agentCompany;
    }

    public void setAgentCompany(String agentCompany) {
        this.agentCompany = agentCompany;
    }

    public String getDemoCustomerEmail() {
        return demoCustomerEmail;
    }

    public void setDemoCustomerEmail(String demoCustomerEmail) {
        this.demoCustomerEmail = demoCustomerEmail;
    }
}

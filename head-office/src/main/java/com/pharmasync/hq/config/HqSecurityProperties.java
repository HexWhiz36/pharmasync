package com.pharmasync.hq.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.List;

@Validated
@ConfigurationProperties(prefix = "pharmasync.hq.security")
public class HqSecurityProperties {

    @NotBlank
    private String adminUsername;

    @NotBlank
    private String adminPassword;

    @Valid
    @NotEmpty
    private List<BranchCredential> branches = new ArrayList<>();

    public String getAdminUsername() {
        return adminUsername;
    }

    public void setAdminUsername(String adminUsername) {
        this.adminUsername = adminUsername;
    }

    public String getAdminPassword() {
        return adminPassword;
    }

    public void setAdminPassword(String adminPassword) {
        this.adminPassword = adminPassword;
    }

    public List<BranchCredential> getBranches() {
        return branches;
    }

    public void setBranches(List<BranchCredential> branches) {
        this.branches = branches;
    }

    public static class BranchCredential {
        @NotBlank
        private String branchId;
        @NotBlank
        private String branchName;
        @NotBlank
        private String regionCode;
        @NotBlank
        private String username;
        @NotBlank
        private String password;

        public String getBranchId() {
            return branchId;
        }

        public void setBranchId(String branchId) {
            this.branchId = branchId;
        }

        public String getBranchName() {
            return branchName;
        }

        public void setBranchName(String branchName) {
            this.branchName = branchName;
        }

        public String getRegionCode() {
            return regionCode;
        }

        public void setRegionCode(String regionCode) {
            this.regionCode = regionCode;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }
}

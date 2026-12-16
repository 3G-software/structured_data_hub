package com.tg.sdh.core;

import java.util.List;

/** Immutable record of data-security metadata for a UniversalRecord. */
public record SecurityInfo(
        Classification classification,
        String ownerId,
        String departmentId,
        List<String> allowedUsers,
        List<String> allowedDepartments,
        List<String> allowedRoles) {

    /** Canonical constructor: null collections become empty lists. */
    public SecurityInfo {
        allowedUsers = allowedUsers != null ? List.copyOf(allowedUsers) : List.of();
        allowedDepartments = allowedDepartments != null ? List.copyOf(allowedDepartments) : List.of();
        allowedRoles = allowedRoles != null ? List.copyOf(allowedRoles) : List.of();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private Classification classification = Classification.INTERNAL;
        private String ownerId;
        private String departmentId;
        private List<String> allowedUsers;
        private List<String> allowedDepartments;
        private List<String> allowedRoles;

        private Builder() {}

        public Builder classification(Classification v) {
            classification = v;
            return this;
        }

        public Builder ownerId(String v) {
            ownerId = v;
            return this;
        }

        public Builder departmentId(String v) {
            departmentId = v;
            return this;
        }

        public Builder allowedUsers(List<String> v) {
            allowedUsers = v;
            return this;
        }

        public Builder allowedDepartments(List<String> v) {
            allowedDepartments = v;
            return this;
        }

        public Builder allowedRoles(List<String> v) {
            allowedRoles = v;
            return this;
        }

        public SecurityInfo build() {
            return new SecurityInfo(
                    classification, ownerId, departmentId, allowedUsers, allowedDepartments, allowedRoles);
        }
    }
}

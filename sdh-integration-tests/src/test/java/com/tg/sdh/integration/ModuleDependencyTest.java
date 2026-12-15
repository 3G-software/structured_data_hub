package com.tg.sdh.integration;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ModuleDependencyTest {

    static JavaClasses ALL;

    @BeforeAll
    static void importClasses() {
        ALL = new ClassFileImporter().importPackages("com.tg.sdh");
    }

    /**
     * No Core-side module (core, schema, mapping, validation, import, storage, connector,
     * starter) may depend on Hub packages. Allowed to reference Hubs: sdh-rest-server
     * (wiring) and this module's test code (E2E fixtures).
     */
    @Test
    void coreModulesMustNotDependOnHubs() {
        noClasses()
                .that()
                .resideInAPackage("com.tg.sdh..")
                .and()
                .resideOutsideOfPackages("com.tg.sdh.hub..", "com.tg.sdh.rest..", "com.tg.sdh.integration..")
                .should()
                .dependOnClassesThat()
                .resideInAPackage("com.tg.sdh.hub..")
                .because("only sdh-rest-server and test code may reference Hub classes (D-20)")
                .check(ALL);
    }

    /** Hub X must not depend on Hub Y: each Hub is an independent vertical slice. */
    @Test
    void hubsMustNotDependOnEachOther() {
        slices().matching("com.tg.sdh.hub.(*)..")
                .should()
                .notDependOnEachOther()
                .check(ALL);
    }

    /** The REST layer must not leak into any other module. */
    @Test
    void onlyRestServerMayDependOnRestPackage() {
        noClasses()
                .that()
                .resideOutsideOfPackages("com.tg.sdh.rest..", "com.tg.sdh.integration..")
                .should()
                .dependOnClassesThat()
                .resideInAPackage("com.tg.sdh.rest..")
                .because("com.tg.sdh.rest is the top of the dependency graph (D-20)")
                .check(ALL);
    }
}

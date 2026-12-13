package com.example.coffee.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

class CoffeeArchitectureTest {
    private static final JavaClasses APPLICATION = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.example.coffee");

    @Test
    void httpApiDoesNotAccessStoresDirectly() {
        noClasses().that().resideInAPackage("com.example.coffee.api..")
                .should().dependOnClassesThat().resideInAPackage("com.example.coffee.store..")
                .check(APPLICATION);
    }

    @Test
    void eventsOnlyDependOnOtherEventsAndTheJdk() {
        classes().that().resideInAPackage("com.example.coffee.event..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("com.example.coffee.event..", "java..")
                .check(APPLICATION);
    }
}

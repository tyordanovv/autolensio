package com.autolendio.autolendio_analytics.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Enforces this codebase's actual hexagonal/DDD conventions (see CLAUDE.md), not textbook
 * purity: domain ports are deliberately typed with application-layer DTOs (Commands, Views,
 * Queries) rather than domain-only types, and "infrastructure" is deliberately cross-cutting
 * glue (JWT filter, websocket publisher, global exception handler) that reaches into
 * adapter.in and application. Those two patterns are intentional and out of scope here.
 * <p>
 * What this suite protects instead: the domain core must never see a delivery mechanism or
 * a framework, output adapters must never see the web layer, every output adapter is reached
 * only through a domain port, and the application.service.* business modules (admin, analytics,
 * auth, car, consumer, system) stay decoupled from each other so the busiest one — analytics —
 * can later move behind its own service boundary with only its adapter.in.web callers needing
 * to change.
 */
class HexagonalArchitectureTest {

    private static final String BASE = "com.autolendio.autolendio_analytics";
    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE);
    }

    @Test
    void domain_must_not_depend_on_adapter_or_infrastructure() {
        noClasses().that().resideInAPackage(BASE + ".domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        BASE + ".adapter..",
                        BASE + ".infrastructure..")
                .because("the domain layer must stay swappable behind any delivery mechanism or framework")
                .check(classes);
    }

    @Test
    void domain_must_not_depend_on_persistence_or_web_frameworks() {
        noClasses().that().resideInAPackage(BASE + ".domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "jakarta.persistence..",
                        "org.springframework.web..",
                        "org.springframework.stereotype..",
                        "org.springframework.data..",
                        "org.springframework.security..")
                .because("JPA/MVC/security-framework types belong on adapter- and application-side classes, never on domain models")
                .check(classes);
    }

    @Test
    void output_adapters_must_not_depend_on_input_adapters() {
        noClasses().that().resideInAPackage(BASE + ".adapter.out..")
                .should().dependOnClassesThat().resideInAPackage(BASE + ".adapter.in..")
                .because("output adapters (persistence/scraper/email) must not know about the delivery mechanism")
                .check(classes);
    }

    @Test
    void output_adapters_must_implement_a_domain_port() {
        classes().that().resideInAPackage(BASE + ".adapter.out..")
                .and().haveSimpleNameEndingWith("Adapter")
                .should(implementAnInterfaceFrom(BASE + ".domain.port.out"))
                .because("every *Adapter class is only reachable through the domain port it implements")
                .check(classes);
    }

    @Test
    void analytics_module_must_stay_decoupled_for_future_extraction() {
        noClasses().that().resideInAPackage(BASE + ".application.service..")
                .and().resideOutsideOfPackage(BASE + ".application.service.analytics..")
                .should().dependOnClassesThat().resideInAPackage(BASE + ".application.service.analytics..")
                .because("other modules may only reach analytics through a domain.port interface (e.g. " +
                        "CarStatsCalculationPort), so analytics can later move behind its own service " +
                        "boundary with only adapter.in.web callers needing to change")
                .check(classes);
    }

    @Test
    void application_service_modules_must_be_free_of_cycles() {
        slices().matching(BASE + ".application.service.(*)..")
                .should().beFreeOfCycles()
                .check(classes);
    }

    private static ArchCondition<JavaClass> implementAnInterfaceFrom(String packageName) {
        return new ArchCondition<JavaClass>("implement an interface residing in '" + packageName + "'") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                boolean satisfied = item.getAllRawInterfaces().stream()
                        .anyMatch(i -> i.getPackageName().startsWith(packageName));
                events.add(new SimpleConditionEvent(item, satisfied,
                        item.getFullName() + (satisfied ? " implements " : " does not implement ")
                                + "an interface from " + packageName));
            }
        };
    }
}

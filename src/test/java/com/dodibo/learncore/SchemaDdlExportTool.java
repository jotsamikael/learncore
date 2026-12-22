package com.dodibo.learncore;

import jakarta.persistence.Entity;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.hibernate.SpringImplicitNamingStrategy;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Dev utility: writes the MySQL DDL Hibernate derives from the entities, without touching a database.
 * Useful to compare entities against Flyway migrations when writing a new migration.
 * <p>
 * Run with: {@code mvnw test -Dskip.npm=true -Dtest=SchemaDdlExportTool -Dddl.out=target/schema.sql}
 */
@EnabledIfSystemProperty(named = "ddl.out", matches = ".+")
class SchemaDdlExportTool {

    @Test
    void export() throws Exception {
        Path out = Path.of(System.getProperty("ddl.out")).toAbsolutePath();
        Files.deleteIfExists(out);

        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("jakarta.persistence.database-product-name", "MySQL")
                .applySetting("jakarta.persistence.database-major-version", "8")
                .applySetting("jakarta.persistence.database-minor-version", "0")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                .applySetting("hibernate.physical_naming_strategy", CamelCaseToUnderscoresNamingStrategy.class.getName())
                .applySetting("hibernate.implicit_naming_strategy", SpringImplicitNamingStrategy.class.getName())
                .applySetting("hibernate.format_sql", "true")
                .applySetting("hibernate.hbm2ddl.delimiter", ";")
                .applySetting("jakarta.persistence.schema-generation.database.action", "none")
                .applySetting("jakarta.persistence.schema-generation.scripts.action", "create")
                .applySetting("jakarta.persistence.schema-generation.scripts.create-target", out.toString())
                .build();

        try {
            MetadataSources sources = new MetadataSources(registry);
            var scanner = new ClassPathScanningCandidateComponentProvider(false);
            scanner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));
            scanner.findCandidateComponents("com.dodibo.learncore").stream()
                    .map(bd -> bd.getBeanClassName())
                    .sorted()
                    .forEach(sources::addAnnotatedClassName);

            sources.buildMetadata().buildSessionFactory().close();
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}

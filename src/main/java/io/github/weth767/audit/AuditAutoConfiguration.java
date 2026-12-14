package io.github.weth767.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.context.annotation.Configuration;

@AutoConfiguration(after = JdbcTemplateAutoConfiguration.class)
@EnableConfigurationProperties(AuditProperties.class)
public class AuditAutoConfiguration {
    @Bean
    @ConditionalOnBean(JdbcTemplate.class)
    @ConditionalOnMissingBean(Audit.class)
    @ConditionalOnProperty(prefix = "audit", name = "destination", havingValue = "jdbc", matchIfMissing = true)
    Audit audit(JdbcTemplate jdbc, ObjectProvider<ObjectMapper> json, AuditProperties configuration,
                        ObjectProvider<AuditContextProvider> provider) {
        AuditTableCreator.createIfNecessary(jdbc, configuration);
        return new JdbcAudit(jdbc, json.getIfAvailable(() -> new ObjectMapper().findAndRegisterModules()), configuration,
                provider.getIfAvailable());
    }

    @Bean
    @ConditionalOnMissingBean({JdbcTemplate.class, Audit.class})
    @ConditionalOnProperty(prefix = "audit", name = "destination", havingValue = "jdbc", matchIfMissing = true)
    Object validateJdbcForAuditTableCreation(AuditProperties properties) {
        if (!properties.isCreateTable()) return new Object();
        throw new IllegalStateException("Cannot create the audit table: no JdbcTemplate is available. "
                + "Configure a DataSource and JDBC driver, or set audit.create-table=false "
                + "and provide an Audit implementation.");
    }

    @Bean
    @ConditionalOnMissingBean(Audit.class)
    @ConditionalOnProperty(prefix = "audit", name = "destination", havingValue = "external-jdbc")
    Audit externalJdbcAudit(BeanFactory beans, ObjectProvider<ObjectMapper> json, AuditProperties configuration,
                            ObjectProvider<AuditContextProvider> provider) {
        JdbcTemplate jdbc = beans.getBean(configuration.getExternalJdbcTemplate(), JdbcTemplate.class);
        AuditTableCreator.createIfNecessary(jdbc, configuration);
        return new JdbcAudit(jdbc, json.getIfAvailable(() -> new ObjectMapper().findAndRegisterModules()),
                configuration, provider.getIfAvailable());
    }

    @Bean
    @ConditionalOnMissingBean(Audit.class)
    @ConditionalOnMissingClass("com.mongodb.client.MongoClient")
    @ConditionalOnProperty(prefix = "audit", name = "destination", havingValue = "mongodb")
    Object validateMongoDriver() {
        throw new IllegalStateException("MongoDB auditing requires the mongodb-driver-sync dependency");
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "com.mongodb.client.MongoClient")
    @ConditionalOnProperty(prefix = "audit", name = "destination", havingValue = "mongodb")
    static class MongoConfiguration {
        @Bean(destroyMethod = "close")
        @ConditionalOnMissingBean(Audit.class)
        Audit mongoAudit(AuditProperties properties, ObjectProvider<ObjectMapper> json,
                         ObjectProvider<AuditContextProvider> provider) {
            if (properties.getMongoUri() == null || properties.getMongoUri().isBlank()) {
                throw new IllegalArgumentException("audit.mongo-uri is required");
            }
            com.mongodb.client.MongoClient client = com.mongodb.client.MongoClients.create(properties.getMongoUri());
            try {
                return new MongoAudit(client, properties,
                        json.getIfAvailable(() -> new ObjectMapper().findAndRegisterModules()), provider.getIfAvailable());
            } catch (RuntimeException e) {
                client.close();
                throw e;
            }
        }
    }
}

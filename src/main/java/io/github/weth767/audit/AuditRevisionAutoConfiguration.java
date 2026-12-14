package io.github.weth767.audit;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.domain.EntityScanPackages;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(before = HibernateJpaAutoConfiguration.class)
@ConditionalOnProperty(prefix = "audit", name = "revision-context", havingValue = "true", matchIfMissing = true)
public class AuditRevisionAutoConfiguration {
    @Bean
    static BeanDefinitionRegistryPostProcessor includeAuditRevision() {
        return new BeanDefinitionRegistryPostProcessor() {
            @Override
            public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
                BeanFactory factory = (BeanFactory) registry;
                List<String> packages = new ArrayList<>();
                if (!registry.containsBeanDefinition(EntityScanPackages.class.getName()) && AutoConfigurationPackages.has(factory)) {
                    packages.addAll(AutoConfigurationPackages.get(factory));
                }
                packages.add("io.github.weth767.audit.revision");
                EntityScanPackages.register(registry, packages);
            }
        };
    }
}

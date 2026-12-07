package io.github.weth767.auditoria;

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
@ConditionalOnProperty(prefix = "auditoria", name = "revisao-contexto", havingValue = "true", matchIfMissing = true)
public class AutoconfiguracaoRevisaoAuditoria {
    @Bean
    static BeanDefinitionRegistryPostProcessor incluirRevisaoAuditoria() {
        return new BeanDefinitionRegistryPostProcessor() {
            @Override
            public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
                BeanFactory factory = (BeanFactory) registry;
                List<String> pacotes = new ArrayList<>();
                if (!registry.containsBeanDefinition(EntityScanPackages.class.getName()) && AutoConfigurationPackages.has(factory)) {
                    pacotes.addAll(AutoConfigurationPackages.get(factory));
                }
                pacotes.add("io.github.weth767.auditoria.revisao");
                EntityScanPackages.register(registry, pacotes);
            }
        };
    }
}

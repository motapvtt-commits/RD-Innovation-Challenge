package com.codenova.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.unit.DataSize;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationConfigTest {

    private static Properties applicationYml() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        return yaml.getObject();
    }

    @Test
    void uploadsStayInMemory() {
        // Multipart parts larger than file-size-threshold (default 0 B) are written to a temp file on disk;
        // the README promises uploaded CVs are parsed in memory and never written to disk.
        Properties props = applicationYml();
        String threshold = props.getProperty("spring.servlet.multipart.file-size-threshold");

        assertThat(threshold).isNotNull();
        assertThat(DataSize.parse(threshold).toBytes())
                .isGreaterThanOrEqualTo(DataSize.parse(props.getProperty("spring.servlet.multipart.max-request-size")).toBytes());
    }
}

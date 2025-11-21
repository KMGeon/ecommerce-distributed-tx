package me.geon.tx.keyValue;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.map.repository.config.EnableMapRepositories;

@Configuration
@EnableMapRepositories(basePackages = "me.geon.tx.keyValue")
public class KeyValueConfig {
}
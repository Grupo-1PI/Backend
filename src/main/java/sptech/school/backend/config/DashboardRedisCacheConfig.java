package sptech.school.backend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericToStringSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

import java.time.Duration;

@Configuration
@EnableCaching
@ConditionalOnProperty(
        name = "app.dashboard.cache.enabled",
        havingValue = "true"
)
public class DashboardRedisCacheConfig implements CachingConfigurer {

    private static final Logger log =
            LoggerFactory.getLogger(DashboardRedisCacheConfig.class);

    @Bean("dashboardCacheManager")
    public CacheManager dashboardCacheManager(
            RedisConnectionFactory connectionFactory) {

        RedisCacheConfiguration config =
                RedisCacheConfiguration.defaultCacheConfig()

                        // Cache expira em 60 segundos
                        .entryTtl(Duration.ofSeconds(60))

                        .disableCachingNullValues()

                        // Prefixo das chaves no Redis
                        .computePrefixWith(
                                name -> "taotenshin:" + name + "::"
                        )

                        // Armazena valores Integer
                        .serializeValuesWith(
                                RedisSerializationContext.SerializationPair
                                        .fromSerializer(
                                                new GenericToStringSerializer<>(Integer.class)
                                        )
                        );

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(config)
                .build();
    }

    // Se Redis falhar, continua consultando MySQL
    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {

            @Override
            public void handleCacheGetError(
                    RuntimeException exception,
                    Cache cache,
                    Object key) {

                log.warn("Erro ao consultar Redis: {}",
                        exception.getMessage());
            }

            @Override
            public void handleCachePutError(
                    RuntimeException exception,
                    Cache cache,
                    Object key,
                    Object value) {

                log.warn("Erro ao salvar no Redis: {}",
                        exception.getMessage());
            }

            @Override
            public void handleCacheEvictError(
                    RuntimeException exception,
                    Cache cache,
                    Object key) {

                log.warn("Erro ao invalidar cache: {}",
                        exception.getMessage());
            }

            @Override
            public void handleCacheClearError(
                    RuntimeException exception,
                    Cache cache) {

                log.warn("Erro ao limpar cache: {}",
                        exception.getMessage());
            }
        };
    }
}


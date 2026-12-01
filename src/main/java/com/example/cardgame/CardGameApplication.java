package com.example.cardgame;

import com.example.cardgame.db.Database;
import com.example.cardgame.db.RedisShoeOrder;
import com.example.cardgame.resources.CardResource;
import com.example.cardgame.resources.ExceptionMappers;
import com.example.cardgame.resources.GameResource;
import com.example.cardgame.resources.LeaderboardResource;
import com.example.cardgame.resources.PlayerResource;
import com.example.cardgame.service.CardService;
import com.example.cardgame.service.GameService;
import com.example.cardgame.service.PlayerService;
import com.example.cardgame.service.Shoe;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.dropwizard.configuration.EnvironmentVariableSubstitutor;
import io.dropwizard.configuration.SubstitutingSourceProvider;
import io.dropwizard.core.Application;
import io.dropwizard.core.setup.Bootstrap;
import io.dropwizard.core.setup.Environment;
import io.dropwizard.db.DataSourceFactory;
import io.dropwizard.jdbi3.JdbiFactory;
import io.dropwizard.jersey.validation.Validators;
import io.dropwizard.lifecycle.Managed;
import jakarta.validation.ValidatorFactory;
import org.flywaydb.core.Flyway;
import org.jdbi.v3.core.Jdbi;
import redis.clients.jedis.JedisPooled;

import java.security.SecureRandom;
import java.util.Locale;

public class CardGameApplication extends Application<CardGameConfiguration> {

    public static void main(String[] args) throws Exception {
        new CardGameApplication().run(args);
    }

    @Override
    public void initialize(Bootstrap<CardGameConfiguration> bootstrap) {
        bootstrap.setConfigurationSourceProvider(new SubstitutingSourceProvider(
                bootstrap.getConfigurationSourceProvider(), new EnvironmentVariableSubstitutor(false)));
        bootstrap.setValidatorFactory(englishValidatorFactory());
    }

    public static ValidatorFactory englishValidatorFactory() {
        return Validators.newConfiguration().defaultLocale(Locale.ENGLISH).buildValidatorFactory();
    }

    @Override
    public void run(CardGameConfiguration config, Environment environment) {
        DataSourceFactory dataSource = config.getDatabase();
        Flyway.configure()
                .dataSource(dataSource.getUrl(), dataSource.getUser(), dataSource.getPassword())
                .load()
                .migrate();

        Jdbi jdbi = new JdbiFactory().build(environment, dataSource, "postgresql");
        Database db = new Database(jdbi);

        JedisPooled redis = new JedisPooled(config.getRedis().getHost(), config.getRedis().getPort());
        environment.lifecycle().manage(new Managed() {
            @Override
            public void start() {
            }

            @Override
            public void stop() {
                redis.close();
            }
        });
        Shoe shoe = new Shoe(new RedisShoeOrder(redis), new SecureRandom());

        // Configured after config parsing, so it only affects API JSON.
        configureJson(environment.getObjectMapper());

        GameService games = new GameService(db, shoe);
        environment.jersey().register(new PlayerResource(new PlayerService(db)));
        environment.jersey().register(new GameResource(games));
        environment.jersey().register(new LeaderboardResource(games));
        environment.jersey().register(new CardResource(new CardService(db, shoe, config.getMaxCardsPerGame())));
        ExceptionMappers.all().forEach(environment.jersey()::register);
    }

    public static ObjectMapper configureJson(ObjectMapper mapper) {
        return mapper.enable(SerializationFeature.WRITE_ENUMS_USING_TO_STRING);
    }
}

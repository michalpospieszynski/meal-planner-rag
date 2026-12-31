package pl.mpospieszynski.mealplanner.account;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.support.GenericConversionService;
import org.springframework.core.serializer.support.DeserializingConverter;
import org.springframework.core.serializer.support.SerializationFailedException;
import org.springframework.core.serializer.support.SerializingConverter;

/** Sesje są w bazie, więc logowanie przetrwa ponowne uruchomienie aplikacji. */
@Configuration(proxyBeanMethods = false)
class SessionConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(SessionConfiguration.class);

    /**
     * Po aktualizacji bibliotek zapisana sesja może być nie do odczytania. Wtedy wystarczy zalogować się ponownie,
     * a bez tego każde żądanie kończyłoby się błędem 500. Nazwę beana wyznacza Spring Session.
     */
    @Bean
    GenericConversionService springSessionConversionService() {
        GenericConversionService conversionService = new GenericConversionService();
        DeserializingConverter deserializer = new DeserializingConverter(SessionConfiguration.class.getClassLoader());
        conversionService.addConverter(Object.class, byte[].class, new SerializingConverter());
        conversionService.addConverter(byte[].class, Object.class, bytes -> {
            try {
                return deserializer.convert(bytes);
            } catch (SerializationFailedException exception) {
                LOG.warn("Stored session attribute cannot be read and is ignored", exception);
                return null;
            }
        });
        return conversionService;
    }
}

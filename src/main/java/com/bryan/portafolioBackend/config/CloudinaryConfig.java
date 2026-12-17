package com.bryan.portafolioBackend.config; // Ajusta a tu paquete

import com.cloudinary.Cloudinary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration // Le dice a Spring: "Oye, lee esto cuando arranques porque tiene configuraciones importantes"
public class CloudinaryConfig {

    @Bean // Le dice a Spring: "Crea este objeto Cloudinary y guárdalo para cuando lo necesitemos luego"
    // Los secretos NO van hardcodeados. Spring los lee desde variables de entorno
    // (definidas en application.properties) para que nadie que vea el repo los robe.
    public Cloudinary cloudinary(@Value("${cloudinary.cloud-name}") String cloudName,
                                 @Value("${cloudinary.api-key}") String apiKey,
                                 @Value("${cloudinary.api-secret}") String apiSecret) {
        Map<String, String> config = new HashMap<>();

        config.put("cloud_name", cloudName);
        config.put("api_key", apiKey);
        config.put("api_secret", apiSecret);

        return new Cloudinary(config);
    }
}

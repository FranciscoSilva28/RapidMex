package mx.unam.fi.rapidmex.principal.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Inicio de sesión con formulario. La sesión la guarda Spring Session en Redis (30 min).
 */
@Configuration
public class Seguridad {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain filtros(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/", "/login", "/registro", "/restaurantes/**", "/error",
                                "/css/**", "/js/**", "/webjars/**", "/actuator/health").permitAll()
                        .requestMatchers("/carrito/**", "/pedidos/**", "/perfil/**").hasRole("CLIENTE")
                        .anyRequest().authenticated())
                .formLogin(f -> f.loginPage("/login")
                        .usernameParameter("correo").passwordParameter("contrasena")
                        .defaultSuccessUrl("/", false).permitAll())
                .logout(l -> l.logoutSuccessUrl("/?salio"));
        return http.build();
    }
}

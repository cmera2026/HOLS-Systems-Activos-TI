package com.hols.activos.controller.api;

import com.hols.activos.constant.ApiRutas;
import com.hols.activos.model.dto.AuthDTO.Login;
import com.hols.activos.model.dto.AuthDTO.Sesion;
import com.hols.activos.service.AuthService;
import com.hols.activos.util.IpCliente;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiRutas.AUTH)
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/login")
    public Sesion login(@Valid @RequestBody Login credenciales, HttpServletRequest request) {
        return service.login(credenciales, IpCliente.de(request));
    }

    @GetMapping("/yo")
    public Sesion yo() {
        return service.renovar();
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout() {
        service.logout();
    }
}

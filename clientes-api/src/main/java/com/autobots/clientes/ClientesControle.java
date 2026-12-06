package com.autobots.clientes;
import org.springframework.web.bind.annotation.*;
import com.autobots.integracao.*;
@RestController @RequestMapping("/empresas/{empresaId}/clientes")
public class ClientesControle extends ConsultaControle { public ClientesControle(AutomanagerCliente origem) { super(origem,"clientes"); } }

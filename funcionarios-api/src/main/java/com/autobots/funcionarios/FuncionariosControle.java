package com.autobots.funcionarios;
import org.springframework.web.bind.annotation.*;
import com.autobots.integracao.*;
@RestController @RequestMapping("/empresas/{empresaId}/funcionarios")
public class FuncionariosControle extends ConsultaControle { public FuncionariosControle(AutomanagerCliente origem) { super(origem,"funcionarios"); } }

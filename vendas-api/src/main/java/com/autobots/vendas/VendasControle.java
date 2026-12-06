package com.autobots.vendas;
import org.springframework.web.bind.annotation.*;
import com.autobots.integracao.*;
@RestController @RequestMapping("/empresas/{empresaId}/vendas")
public class VendasControle extends ConsultaControle { public VendasControle(AutomanagerCliente origem) { super(origem,"vendas"); } }

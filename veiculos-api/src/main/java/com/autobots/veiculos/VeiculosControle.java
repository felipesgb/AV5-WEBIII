package com.autobots.veiculos;
import org.springframework.web.bind.annotation.*;
import com.autobots.integracao.*;
@RestController @RequestMapping("/empresas/{empresaId}/veiculos")
public class VeiculosControle extends ConsultaControle { public VeiculosControle(AutomanagerCliente origem) { super(origem,"veiculos"); } }

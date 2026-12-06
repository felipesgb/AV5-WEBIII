package com.autobots.catalogo;
import org.springframework.web.bind.annotation.*;
import com.autobots.integracao.*;
@RestController @RequestMapping("/empresas/{empresaId}/catalogo")
public class CatalogoControle extends ConsultaControle { public CatalogoControle(AutomanagerCliente origem) { super(origem,"catalogo"); } }

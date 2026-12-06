package com.autobots.catalogo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import com.autobots.integracao.SegurancaIntegracao;
@SpringBootApplication @Import(SegurancaIntegracao.class)
public class CatalogoApplication { public static void main(String[] args) { SpringApplication.run(CatalogoApplication.class,args); } }

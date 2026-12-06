package com.autobots.vendas;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import com.autobots.integracao.SegurancaIntegracao;
@SpringBootApplication @Import(SegurancaIntegracao.class)
public class VendasApplication { public static void main(String[] args) { SpringApplication.run(VendasApplication.class,args); } }

package com.autobots.clientes;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import com.autobots.integracao.SegurancaIntegracao;
@SpringBootApplication @Import(SegurancaIntegracao.class)
public class ClientesApplication { public static void main(String[] args) { SpringApplication.run(ClientesApplication.class,args); } }

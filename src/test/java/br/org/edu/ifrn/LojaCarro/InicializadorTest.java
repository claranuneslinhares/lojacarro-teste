package br.org.edu.ifrn.LojaCarro;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.junit.jupiter.api.Assertions.*;

class InicializadorTest {

    @TempDir
    Path pasta;

    @Test
    void recusaEntregaSemOsServicos() throws Exception {
        try (var recursos = new URLClassLoader(new URL[0], null)) {
            var erro = assertThrows(
                    IllegalStateException.class,
                    () -> Inicializador.extrair(recursos, pasta));

            assertTrue(
                    erro.getMessage().contains("gerar-entrega.ps1"));
        }
    }

    @Test
    void extraiOsTresJarsIncluidos() throws Exception {
        Path origem = Files.createDirectory(
                pasta.resolve("origem"));

        Path servicos = Files.createDirectory(
                origem.resolve("servicos"));

        for (String nome : new String[]{
                "log.jar",
                "gerencia-usuarios.jar",
                "testdrive.jar"
        }) {
            Files.writeString(servicos.resolve(nome), nome);
        }

        Path destino = Files.createDirectory(
                pasta.resolve("destino"));

        try (var recursos = new URLClassLoader(
                new URL[]{origem.toUri().toURL()}, null)) {

            var jars = Inicializador.extrair(recursos, destino);

            assertEquals(3, jars.size());
            assertEquals(
                    "testdrive.jar",
                    Files.readString(jars.get(2)));
        }
    }

    @Test
    void esperaInicioEEncerraProcessoFilho() throws Exception {
        Path jar = criarJar(
                "System.out.println("
                        + "\"Started ExemploApplication in 1 second\");"
                        + "Thread.sleep(60000);");

        Process processo;
        Path temporaria;

        try (var servicos = new Inicializador.Servicos(
                mensagem -> fail(mensagem))) {

            temporaria = servicos.pasta;
            processo = servicos.iniciar(
                    jar, "ExemploApplication");

            assertTrue(processo.isAlive());
        }

        assertFalse(processo.isAlive());
        assertFalse(Files.exists(temporaria));
    }

    @Test
    void acusaFalhaDoFilhoAntesDeDeclararInicio() throws Exception {
        Path jar = criarJar("System.exit(7);");

        try (var servicos = new Inicializador.Servicos(
                mensagem -> fail(mensagem))) {

            var erro = assertThrows(
                    ExecutionException.class,
                    () -> servicos.iniciar(
                            jar, "ExemploApplication"));

            assertTrue(
                    erro.getCause().getMessage().contains("código 7"));
        }
    }

    private Path criarJar(String corpo) throws Exception {
        Path fonte = pasta.resolve("ExemploApplication.java");

        Files.writeString(
                fonte,
                "public class ExemploApplication {"
                        + "public static void main(String[] args) "
                        + "throws Exception {"
                        + corpo
                        + "}}");

        assertEquals(
                0,
                ToolProvider.getSystemJavaCompiler().run(
                        null,
                        null,
                        null,
                        "-encoding",
                        "UTF-8",
                        "-d",
                        pasta.toString(),
                        fonte.toString()));

        Manifest manifesto = new Manifest();

        manifesto.getMainAttributes().put(
                Attributes.Name.MANIFEST_VERSION,
                "1.0");

        manifesto.getMainAttributes().put(
                Attributes.Name.MAIN_CLASS,
                "ExemploApplication");

        Path jar = pasta.resolve("exemplo.jar");

        try (var saida = new JarOutputStream(
                Files.newOutputStream(jar),
                manifesto)) {

            saida.putNextEntry(
                    new JarEntry("ExemploApplication.class"));

            Files.copy(
                    pasta.resolve("ExemploApplication.class"),
                    saida);

            saida.closeEntry();
        }

        return jar;
    }
}
package br.org.edu.ifrn.LojaCarro;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public class Inicializador {

    private static final List<String> ARQUIVOS = List.of(
            "log.jar", "gerencia-usuarios.jar", "testdrive.jar");

    public static void main(String[] args) throws Exception {
        Servicos servicos = new Servicos(mensagem -> {
            System.err.println(mensagem);
            System.exit(1);
        });

        Runtime.getRuntime().addShutdownHook(
                new Thread(servicos::close));

        try {
            List<Path> jars = extrair(
                    Inicializador.class.getClassLoader(),
                    servicos.pasta);

            servicos.iniciar(jars.get(0), "LogApplication");
            servicos.iniciar(jars.get(1), "GerenciaUsuariosApplication");
            servicos.iniciar(jars.get(2), "TestDriveApplication");

            LojaCarroApplication.main(args);

            System.out.println(
                    "Serviços iniciados: LojaCarro 8080, "
                            + "usuários 8081 e test drive 8083.");
        } catch (Exception erro) {
            servicos.close();
            throw erro;
        }
    }

    static List<Path> extrair(
            ClassLoader recursos,
            Path pasta
    ) throws Exception {
        List<Path> jars = new ArrayList<>();

        for (String nome : ARQUIVOS) {
            try (var entrada = recursos.getResourceAsStream(
                    "servicos/" + nome)) {

                if (entrada == null) {
                    throw new IllegalStateException(
                            "Serviço ausente: " + nome
                                    + ". Gere a entrega com gerar-entrega.ps1.");
                }

                Path destino = pasta.resolve(nome);
                Files.copy(entrada, destino);
                jars.add(destino);
            }
        }

        return jars;
    }

    static final class Servicos implements AutoCloseable {
        final Path pasta;

        private final List<Process> processos =
                new CopyOnWriteArrayList<>();

        private final AtomicBoolean encerrando =
                new AtomicBoolean();

        private final Consumer<String> falha;

        Servicos(Consumer<String> falha) throws Exception {
            this.falha = falha;
            this.pasta = Files.createTempDirectory(
                    "lojacarro-servicos-");
        }

        Process iniciar(
                Path jar,
                String application
        ) throws Exception {
            String java = Path.of(
                    System.getProperty("java.home"),
                    "bin",
                    System.getProperty("os.name").startsWith("Windows")
                            ? "java.exe"
                            : "java"
            ).toString();

            Process processo = new ProcessBuilder(
                    java,
                    "-Dfile.encoding=UTF-8",
                    "-jar",
                    jar.toAbsolutePath().toString()
            )
                    .redirectErrorStream(true)
                    .start();

            processos.add(processo);

            CompletableFuture<Void> pronto =
                    new CompletableFuture<>();

            Thread saida = new Thread(() -> {
                try (var leitor = new BufferedReader(
                        new InputStreamReader(
                                processo.getInputStream(),
                                StandardCharsets.UTF_8))) {

                    String linha;

                    while ((linha = leitor.readLine()) != null) {
                        System.out.println(
                                "[" + application + "] " + linha);

                        if (linha.contains(
                                "Started " + application + " in ")) {
                            pronto.complete(null);
                        }
                    }
                } catch (Exception erro) {
                    pronto.completeExceptionally(erro);
                }
            }, "saida-" + application);

            saida.setDaemon(true);
            saida.start();

            processo.onExit().thenAccept(finalizado -> {
                String mensagem = application
                        + " encerrou com código "
                        + finalizado.exitValue();

                if (!pronto.completeExceptionally(
                        new IllegalStateException(mensagem))
                        && !encerrando.get()) {
                    falha.accept(mensagem);
                }
            });

            pronto.get(120, TimeUnit.SECONDS);
            return processo;
        }

        @Override
        public void close() {
            if (!encerrando.compareAndSet(false, true)) {
                return;
            }

            processos.forEach(Process::destroy);

            for (Process processo : processos) {
                try {
                    if (!processo.waitFor(5, TimeUnit.SECONDS)) {
                        processo.destroyForcibly()
                                .waitFor(5, TimeUnit.SECONDS);
                    }
                } catch (InterruptedException erro) {
                    processo.destroyForcibly();
                    Thread.currentThread().interrupt();
                }
            }

            for (String nome : ARQUIVOS) {
                try {
                    Files.deleteIfExists(pasta.resolve(nome));
                } catch (Exception erro) {
                    System.err.println(
                            "Não foi possível limpar " + nome);
                }
            }

            try {
                Files.deleteIfExists(pasta);
            } catch (Exception erro) {
                System.err.println(
                        "Não foi possível limpar " + pasta);
            }
        }
    }
}
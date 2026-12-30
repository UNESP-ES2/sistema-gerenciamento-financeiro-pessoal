package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.controller.ControladorContaBancaria;
import br.unesp.fct.sgfp.controller.ControladorLancamentoFinanceiro;
import br.unesp.fct.sgfp.controller.ControladorRecorrenciaMensal;
import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.ContaCorrente;
import br.unesp.fct.sgfp.model.FabricaConexao;
import br.unesp.fct.sgfp.model.PerfilDeUsuario;
import br.unesp.fct.sgfp.model.RecorrenciaMensal;
import br.unesp.fct.sgfp.model.Registro;
import br.unesp.fct.sgfp.model.RepositorioDeContas;
import br.unesp.fct.sgfp.model.RepositorioDeLancamentos;
import br.unesp.fct.sgfp.model.RepositorioDeRecorrencias;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.model.TransferenciaInterna;
import br.unesp.fct.sgfp.view.TelaLancamentosFinanceiros;
import br.unesp.fct.sgfp.view.TelaRecorrenciasMensais;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Regressão DEV-02 — Defeitos Remanescentes das Sprints 1 e 2 (CT-S2-009, 021, 028, 033, 035, 039, 047, 048)")
public class Dev02RegressaoSprint1ESprint2Test {

    private PerfilDeUsuario perfil;
    private ControladorContaBancaria controladorConta;
    private ControladorLancamentoFinanceiro controladorLanc;
    private ControladorRecorrenciaMensal controladorRec;
    private RepositorioDeContas repoContas;
    private RepositorioDeLancamentos repoLanc;
    private RepositorioDeRecorrencias repoRec;
    private TelaLancamentosFinanceiros telaLanc;
    private TelaRecorrenciasMensais telaRec;
    private ContaCorrente contaAlfa;
    private ContaCorrente contaBeta;

    @BeforeEach
    void setUp() {
        FabricaConexao.setUrlBanco("jdbc:sqlite:sgfp_teste.db");
        FabricaConexao.inicializarBanco();

        try (Connection conn = FabricaConexao.getConexao();
             Statement stmt = conn.createStatement()) {
            stmt.execute("DROP TRIGGER IF EXISTS trg_falha_lancamento");
            stmt.execute("DROP TRIGGER IF EXISTS trg_falha_conta");
            stmt.execute("DELETE FROM lancamento");
            stmt.execute("DELETE FROM recorrencia");
            stmt.execute("DELETE FROM conta");
            stmt.execute("DELETE FROM perfil");
        } catch (Exception e) {
            fail("Falha ao limpar base de teste: " + e.getMessage());
        }

        Sessao.getInstancia().desconectar();
        perfil = new PerfilDeUsuario("Gabriel", "senha123");
        Sessao.getInstancia().autenticar("Gabriel", "senha123");
        Sessao.getInstancia().setPerfilAtivo(perfil);

        repoContas = new RepositorioDeContas();
        repoLanc = new RepositorioDeLancamentos();
        repoRec = new RepositorioDeRecorrencias();

        Date inicioMes = Date.from(LocalDate.now().withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
        contaAlfa = ContaCorrente.criar("ContaAlfa", "conta corrente", new BigDecimal("1000.00"), inicioMes, "Banco A", "0001", "000100");
        contaBeta = ContaCorrente.criar("ContaBeta", "conta corrente", new BigDecimal("500.00"), inicioMes, "Banco B", "0002", "000200");
        perfil.adicionarConta(contaAlfa);
        perfil.adicionarConta(contaBeta);

        controladorConta = new ControladorContaBancaria(perfil);
        controladorLanc = new ControladorLancamentoFinanceiro(repoLanc);
        controladorLanc.setContasReferencia(Arrays.asList(contaAlfa, contaBeta));
        telaLanc = new TelaLancamentosFinanceiros(controladorLanc);
        controladorLanc.setTelaLancamentosFinanceiros(telaLanc);

        controladorRec = new ControladorRecorrenciaMensal(repoRec, repoLanc);
        controladorRec.setContasReferencia(Arrays.asList(contaAlfa, contaBeta));
        telaRec = new TelaRecorrenciasMensais(controladorRec);
        controladorRec.setTelaRecorrenciasMensais(telaRec);
    }

    @Test
    @DisplayName("CT-S2-009: Renomear conta com movimentações deve preservar saldo_inicial e saldo atual no SQLite")
    void testPreservarSaldoInicialAoRenomearContaComMovimentacoes() {
        Registro rec = controladorLanc.registrarLancamentoFinanceiro(
                new BigDecimal("50.00"), "receita", "realizado",
                LocalDate.now(), YearMonth.now(), null, "Freela", contaAlfa);
        assertNotNull(rec);
        assertEquals(0, new BigDecimal("1050.00").compareTo(contaAlfa.getSaldo()));

        controladorConta.atualizarContaBancaria(
                contaAlfa.getIdentificador(), "ContaRenomeada", "conta corrente",
                contaAlfa.getSaldo(), contaAlfa.getDataDeReferencia(),
                contaAlfa.getNomeDoBanco(), contaAlfa.getNumeroDaAgencia(), contaAlfa.getNumeroDaConta());

        List<ContaBancaria> recarregadas = repoContas.obterContas();
        ContaBancaria persistida = recarregadas.stream()
                .filter(c -> c.getIdentificador() == contaAlfa.getIdentificador())
                .findFirst()
                .orElseThrow();

        assertEquals("ContaRenomeada", persistida.getNomeDaContaBancaria());
        assertEquals(0, new BigDecimal("1050.00").compareTo(persistida.getSaldo()), "Saldo atual deve permanecer 1050.00");
        assertEquals(0, new BigDecimal("1000.00").compareTo(persistida.getSaldoInicial()), "saldo_inicial deve permanecer 1000.00");
    }

    @Test
    @DisplayName("CT-S2-021: Editar lançamento passando instância Java distinta do mesmo ID de conta deve preservar o estorno")
    void testEditarRegistroComInstanciasDistintasMesmoId() {
        Registro desp = controladorLanc.registrarLancamentoFinanceiro(
                new BigDecimal("200.00"), "despesa", "realizado",
                LocalDate.now(), YearMonth.now(), null, "Mercado", contaAlfa);
        assertNotNull(desp);
        assertEquals(0, new BigDecimal("800.00").compareTo(contaAlfa.getSaldo()));

        // Cria nova instância Java com mesmo ID e saldo 800.00 (simulando recarga independente da UI)
        ContaCorrente contaRefB = ContaCorrente.criar("ContaAlfa", "conta corrente", new BigDecimal("800.00"),
                contaAlfa.getDataDeReferencia(), "Banco A", "0001", "000100");
        contaRefB.setIdentificador(contaAlfa.getIdentificador());

        boolean ok = controladorLanc.editarRegistroFinanceiro(
                desp.getIdentificador(), new BigDecimal("150.00"), "despesa", "realizado",
                LocalDate.now(), YearMonth.now(), null, "Mercado revisado", contaRefB);
        assertTrue(ok);

        assertEquals(0, new BigDecimal("850.00").compareTo(contaRefB.getSaldo()));
        ContaBancaria persistida = repoContas.obterContas().stream()
                .filter(c -> c.getIdentificador() == contaAlfa.getIdentificador())
                .findFirst().orElseThrow();
        assertEquals(0, new BigDecimal("850.00").compareTo(persistida.getSaldo()),
                "Saldo persistido deve refletir estorno (+200) e novo valor (-150) = 850.00");
    }

    @Test
    @DisplayName("CT-S2-033: Editar transferência passando instâncias Java distintas do mesmo ID deve preservar estornos")
    void testEditarTransferenciaComInstanciasDistintasMesmoId() {
        TransferenciaInterna trans = controladorLanc.registrarTransferenciaInterna(
                new BigDecimal("200.00"), LocalDate.now(), contaAlfa, contaBeta);
        assertNotNull(trans);
        // Alfa=800, Beta=700

        ContaCorrente alfaRefB = ContaCorrente.criar("ContaAlfa", "conta corrente", new BigDecimal("800.00"),
                contaAlfa.getDataDeReferencia(), "Banco A", "0001", "000100");
        alfaRefB.setIdentificador(contaAlfa.getIdentificador());

        ContaCorrente betaRefB = ContaCorrente.criar("ContaBeta", "conta corrente", new BigDecimal("700.00"),
                contaBeta.getDataDeReferencia(), "Banco B", "0002", "000200");
        betaRefB.setIdentificador(contaBeta.getIdentificador());

        boolean ok = controladorLanc.editarTransferenciaInterna(
                trans.getIdentificador(), new BigDecimal("150.00"), LocalDate.now(), alfaRefB, betaRefB);
        assertTrue(ok);

        assertEquals(0, new BigDecimal("850.00").compareTo(alfaRefB.getSaldo()));
        assertEquals(0, new BigDecimal("650.00").compareTo(betaRefB.getSaldo()));
    }

    @Test
    @DisplayName("CT-S2-028 (RF4.5.1): Exclusão física de lançamento com situação 'cancelado' deve ser bloqueada")
    void testBloquearExclusaoFisicaDeLancamentoCancelado() {
        RecorrenciaMensal rec = controladorRec.cadastrarRecorrencia(
                "despesa", new BigDecimal("120.00"), contaAlfa,
                LocalDate.now(), LocalDate.now().getDayOfMonth(), "Streaming");
        assertNotNull(rec);

        assertTrue(controladorRec.encerrarRecorrencia(rec));
        Registro cancelado = repoLanc.buscarOcorrenciaRecorrenciaNoMes(
                rec.getIdentificador(), YearMonth.now(), Arrays.asList(contaAlfa, contaBeta));
        assertNotNull(cancelado);
        assertEquals("cancelado", cancelado.getSituacao());

        boolean excluiu = controladorLanc.excluirLancamentoFinanceiro(cancelado.getIdentificador());
        assertFalse(excluiu, "Lançamento cancelado é terminal e não pode ser excluído fisicamente");
        assertNotNull(repoLanc.buscarPorId(cancelado.getIdentificador(), Arrays.asList(contaAlfa, contaBeta)),
                "Registro cancelado deve permanecer preservado no SQLite");
    }

    @Test
    @DisplayName("CT-S2-039 (RF4.20): Confirmação de previsão pertencente a mês futuro deve ser bloqueada sem duplicar")
    void testBloquearConfirmacaoDePrevisaoDeMesFuturo() {
        LocalDate dataFutura = LocalDate.now().plusMonths(1).withDayOfMonth(10);
        Registro prevFutura = controladorLanc.registrarLancamentoFinanceiro(
                new BigDecimal("100.00"), "despesa", "previsto",
                dataFutura, YearMonth.from(dataFutura), null, "Viagem futura", contaAlfa);
        assertNotNull(prevFutura);

        boolean confirmou = controladorLanc.confirmarPrevisao(
                prevFutura.getIdentificador(), new BigDecimal("100.00"), LocalDate.now());
        assertFalse(confirmou, "Previsão de mês futuro não deve ser confirmada nem cair no ramo histórico");
        assertNotNull(telaLanc.getMensagemErro());
        assertFalse(telaLanc.getMensagemErro().contains("RF"), "Mensagem de UI não deve conter siglas técnicas");
        assertEquals(0, new BigDecimal("1000.00").compareTo(contaAlfa.getSaldo()));
        assertFalse(repoLanc.existeRealizadoVinculado(prevFutura.getIdentificador()));
    }

    @Test
    @DisplayName("CT-S2-035: Falha no SQLite durante transferência deve reverter banco e restaurar saldos em memória")
    void testRollbackAtomicoMemoriaESqliteEmTransferencia() throws Exception {
        try (Connection conn = FabricaConexao.getConexao();
             Statement stmt = conn.createStatement()) {
            stmt.execute("""
                CREATE TRIGGER trg_falha_conta BEFORE UPDATE ON conta
                WHEN NEW.id = %d
                BEGIN
                    SELECT RAISE(ABORT, 'Falha simulada na segunda conta');
                END;
            """.formatted(contaBeta.getIdentificador()));
        }

        assertThrows(RuntimeException.class, () ->
                controladorLanc.registrarTransferenciaInterna(new BigDecimal("200.00"), LocalDate.now(), contaAlfa, contaBeta));

        // Memória deve ter sido restaurada
        assertEquals(0, new BigDecimal("1000.00").compareTo(contaAlfa.getSaldo()), "Saldo em memória da origem deve ser restaurado");
        assertEquals(0, new BigDecimal("500.00").compareTo(contaBeta.getSaldo()), "Saldo em memória do destino deve ser restaurado");

        // SQLite também deve ter sido revertido completamente
        try (Connection conn = FabricaConexao.getConexao();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM lancamento")) {
            assertTrue(rs.next());
            assertEquals(0, rs.getInt(1), "Nenhuma transferência parcial deve existir no SQLite");
        }
    }

    @Test
    @DisplayName("CT-S2-047: Editar dia de repetição para data anterior à dataInicial deve ser bloqueado")
    void testBloquearEdicaoDiaRepeticaoAnteriorADataInicial() {
        LocalDate hoje = LocalDate.now();
        int diaInicio = Math.min(Math.max(hoje.getDayOfMonth(), 15), 25);
        LocalDate dataInicial = hoje.withDayOfMonth(diaInicio);
        int diaRepeticaoOriginal = Math.min(diaInicio + 2, YearMonth.now().lengthOfMonth());

        RecorrenciaMensal rec = controladorRec.cadastrarRecorrencia(
                "despesa", new BigDecimal("100.00"), contaAlfa,
                dataInicial, diaRepeticaoOriginal, "Academia", dataInicial);
        assertNotNull(rec);

        boolean editou = controladorRec.editarRecorrencia(
                rec, new BigDecimal("110.00"), "Academia Plus", 1, YearMonth.from(dataInicial));
        assertFalse(editou, "Edição que deslocaria previsão para antes da dataInicial deve ser bloqueada");
        assertEquals(diaRepeticaoOriginal, rec.getDiaDeRepeticao());
        assertNotNull(telaRec.getMensagemErro());
    }

    @Test
    @DisplayName("CT-S2-048: Falha ao cancelar previsão no encerramento de recorrência deve reverter status no SQLite e memória")
    void testAtomicidadeEncerramentoRecorrenciaEmFalhaSqlite() throws Exception {
        RecorrenciaMensal rec = controladorRec.cadastrarRecorrencia(
                "despesa", new BigDecimal("90.00"), contaAlfa,
                LocalDate.now(), LocalDate.now().getDayOfMonth(), "Clube");
        assertNotNull(rec);

        try (Connection conn = FabricaConexao.getConexao();
             Statement stmt = conn.createStatement()) {
            stmt.execute("""
                CREATE TRIGGER trg_falha_lancamento BEFORE UPDATE ON lancamento
                BEGIN
                    SELECT RAISE(ABORT, 'Falha simulada ao cancelar previsão');
                END;
            """);
        }

        assertThrows(RuntimeException.class, () -> controladorRec.encerrarRecorrencia(rec));

        assertEquals("ativa", rec.getStatus(), "Status em memória deve permanecer 'ativa' após rollback");
        RecorrenciaMensal persistida = repoRec.buscarPorId(rec.getIdentificador(), Arrays.asList(contaAlfa, contaBeta));
        assertEquals("ativa", persistida.getStatus(), "Status no SQLite deve ter sofrido rollback para 'ativa'");
    }

    @Test
    @DisplayName("PR2 #1: Buscar conta inexistente deve notificar mensagem de erro nas telas de consulta e edição")
    void testNotificarErroQuandoContaNaoEncontrada() {
        br.unesp.fct.sgfp.view.TelaConsultaContaBancaria telaConsulta =
                new br.unesp.fct.sgfp.view.TelaConsultaContaBancaria(controladorConta);
        controladorConta.consultarContaBancaria("ContaInexistente");
        assertNull(telaConsulta.getContaExibida());
        assertEquals("Conta bancária não encontrada.", telaConsulta.getMensagemErro());

        br.unesp.fct.sgfp.view.TelaEditarContaBancaria telaEdicao =
                new br.unesp.fct.sgfp.view.TelaEditarContaBancaria(controladorConta);
        controladorConta.obterConta("ContaInexistente");
        assertEquals("Conta bancária não encontrada.", telaEdicao.getMensagemErro());
    }

    @Test
    @DisplayName("PR2 #2 (RF4.5 / RF4.15): Editar e excluir lançamentos de meses futuros devem ser bloqueados")
    void testBloquearEdicaoEExclusaoDeLancamentoDeMesFuturo() {
        LocalDate dataFutura = LocalDate.now().plusMonths(1).withDayOfMonth(10);
        Registro prevFutura = controladorLanc.registrarLancamentoFinanceiro(
                new BigDecimal("180.00"), "despesa", "previsto",
                dataFutura, YearMonth.from(dataFutura), null, "Despesa futura", contaAlfa);
        assertNotNull(prevFutura);

        br.unesp.fct.sgfp.view.TelaEditarRegistro telaEdit =
                new br.unesp.fct.sgfp.view.TelaEditarRegistro(controladorLanc);
        controladorLanc.setTelaEditarRegistro(telaEdit);

        assertFalse(controladorLanc.editarRegistroFinanceiro(
                prevFutura.getIdentificador(), new BigDecimal("200.00"), "despesa", "previsto",
                dataFutura, YearMonth.from(dataFutura), null, "Editada", contaAlfa),
                "Edição de mês futuro deve ser bloqueada");
        assertNotNull(telaEdit.getMensagemErro());

        assertFalse(controladorLanc.excluirLancamentoFinanceiro(prevFutura.getIdentificador()),
                "Exclusão de mês futuro deve ser bloqueada");
        assertNotNull(repoLanc.buscarPorId(prevFutura.getIdentificador(), Arrays.asList(contaAlfa, contaBeta)));
    }

    @Test
    @DisplayName("PR2 #3 (RF4.13 / RF4.25): Editar previsão vinculada a recorrência deve exigir uso da tela de Recorrências Mensais")
    void testBloquearEdicaoDiretaDePrevisaoDeRecorrencia() {
        RecorrenciaMensal rec = controladorRec.cadastrarRecorrencia(
                "despesa", new BigDecimal("150.00"), contaAlfa,
                LocalDate.now(), LocalDate.now().getDayOfMonth(), "Plano Saude");
        assertNotNull(rec);

        Registro prevRec = repoLanc.buscarOcorrenciaRecorrenciaNoMes(
                rec.getIdentificador(), YearMonth.now(), Arrays.asList(contaAlfa, contaBeta));
        assertNotNull(prevRec);

        br.unesp.fct.sgfp.view.TelaEditarRegistro telaEdit =
                new br.unesp.fct.sgfp.view.TelaEditarRegistro(controladorLanc);
        controladorLanc.setTelaEditarRegistro(telaEdit);

        boolean editou = controladorLanc.editarRegistroFinanceiro(
                prevRec.getIdentificador(), new BigDecimal("199.00"), "despesa", "previsto",
                LocalDate.now(), YearMonth.now(), null, "Alterado direto", contaAlfa);
        assertFalse(editou, "Previsão de recorrência deve ser editada pela tela de Recorrências Mensais");
        assertNotNull(telaEdit.getMensagemErro());
    }

    @Test
    @DisplayName("PR2 #4 (RNF1.1): Modal de registro deve bloquear ação sem sessão autenticada")
    void testBloquearAcaoModalSemSessaoAutenticada() {
        Sessao.getInstancia().desconectar();
        br.unesp.fct.sgfp.view.TelaRegistrarLancamentoFinanceiroComum modal =
                new br.unesp.fct.sgfp.view.TelaRegistrarLancamentoFinanceiroComum(controladorLanc);
        modal.acaoSalvar();
        assertEquals("É necessário estar autenticado para registrar lançamentos.", modal.getMensagemErro());
    }

    @Test
    @DisplayName("SQA-08 / Reteste S1: Modais instanciados pelo construtor padrão (FXMLLoader) devem inicializar controlador sem NPE")
    void testModaisConstrutorPadraoInicializamControladorSemNpe() {
        br.unesp.fct.sgfp.view.TelaRegistrarLancamentoFinanceiroComum modalReg =
                new br.unesp.fct.sgfp.view.TelaRegistrarLancamentoFinanceiroComum();
        assertDoesNotThrow(() -> {
            modalReg.initialize();
            modalReg.acaoSalvar();
        });
        assertNotNull(modalReg.getMensagemErro());

        br.unesp.fct.sgfp.view.TelaRegistrarTransferenciaInterna modalTransf =
                new br.unesp.fct.sgfp.view.TelaRegistrarTransferenciaInterna();
        assertDoesNotThrow(() -> {
            modalTransf.initialize();
            modalTransf.acaoSalvar();
        });
        assertNotNull(modalTransf.getMensagemErro());

        br.unesp.fct.sgfp.view.TelaEditarRegistro modalEditReg =
                new br.unesp.fct.sgfp.view.TelaEditarRegistro();
        assertDoesNotThrow(() -> {
            modalEditReg.initialize();
            modalEditReg.acaoSalvar();
        });
        assertNotNull(modalEditReg.getMensagemErro());

        br.unesp.fct.sgfp.view.TelaEditarTransferenciaInterna modalEditTransf =
                new br.unesp.fct.sgfp.view.TelaEditarTransferenciaInterna();
        assertDoesNotThrow(() -> {
            modalEditTransf.initialize();
            modalEditTransf.acaoSalvar();
        });
        assertNotNull(modalEditTransf.getMensagemErro());
    }
}

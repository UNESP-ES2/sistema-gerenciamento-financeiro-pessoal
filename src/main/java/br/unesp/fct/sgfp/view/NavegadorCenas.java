package br.unesp.fct.sgfp.view;

import br.unesp.fct.sgfp.model.ContaBancaria;
import br.unesp.fct.sgfp.model.RepositorioDeCredenciais;
import br.unesp.fct.sgfp.model.Sessao;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Gerenciador centralizado de navegação entre cenas JavaFX para janela única.
 * Permite transição entre Apresentação Pública, Autenticação, Cadastro e Dashboard Autenticado (RF1.3, RF2.1).
 */
public class NavegadorCenas {

	private static Stage palcoPrincipal;
	private static Runnable acaoPosAutenticacao;

	public static void setPalcoPrincipal(Stage stage) {
		palcoPrincipal = stage;
	}

	public static Stage getPalcoPrincipal() {
		return palcoPrincipal;
	}

	public static void definirAcaoPosAutenticacao(Runnable acao) {
		acaoPosAutenticacao = acao;
	}

	public static void limparAcaoPosAutenticacao() {
		acaoPosAutenticacao = null;
	}

	public static Runnable consumirAcaoPosAutenticacao() {
		Runnable acao = acaoPosAutenticacao;
		acaoPosAutenticacao = null;
		return acao;
	}

	/**
	 * Redireciona para uma funcionalidade protegida, exigindo cadastro ou login quando não autenticado (RF1.3.1, RF1.3.2, RF1.3.5).
	 */
	public static void irParaAcessoProtegido(Runnable acaoPosAuth) {
		definirAcaoPosAutenticacao(acaoPosAuth);

		if (Sessao.getInstancia().isAutenticado()) {
			irParaDashboard();
		} else if (new RepositorioDeCredenciais().verificarExistenciaPerfil()) {
			irParaLogin();
		} else {
			irParaCadastro();
		}
	}

	public static void irParaLogin() {
		trocarCena("/br/unesp/fct/sgfp/auth-view.fxml", "SGFP - Acesso ao Sistema", 520, 650);
	}

	public static void irParaCadastro() {
		trocarCena("/br/unesp/fct/sgfp/cadastrar-perfil-view.fxml", "SGFP - Criar Perfil", 520, 640);
	}

	public static void irParaDashboard() {
		trocarCena("/br/unesp/fct/sgfp/dashboard-view.fxml", "SGFP - Gestão Financeira Pessoal", 1020, 720);

		if (Sessao.getInstancia().isAutenticado()) {
			Runnable pendente = consumirAcaoPosAutenticacao();
			if (pendente != null) {
				Platform.runLater(pendente);
			}
		}
	}

	public static void irParaLancamentos() {
		if (!Sessao.getInstancia().isAutenticado()) {
			irParaAcessoProtegido(NavegadorCenas::irParaLancamentos);
			return;
		}
		trocarCena("/br/unesp/fct/sgfp/lancamentos-view.fxml", "SGFP - Lançamentos Financeiros", 1100, 740);
	}

	/**
	 * Abre a tela de lançamentos já filtrada na conta bancária escolhida (RF2.2, RF2.3, RF4.33).
	 */
	public static void irParaLancamentosDaConta(ContaBancaria conta) {
		if (palcoPrincipal == null) {
			return;
		}
		if (!Sessao.getInstancia().isAutenticado()) {
			irParaAcessoProtegido(() -> irParaLancamentosDaConta(conta));
			return;
		}
		try {
			FXMLLoader loader = new FXMLLoader(NavegadorCenas.class.getResource("/br/unesp/fct/sgfp/lancamentos-view.fxml"));
			Parent raiz = loader.load();
			TelaLancamentosFinanceiros controller = loader.getController();
			if (controller != null && conta != null) {
				controller.preSelecionarConta(conta);
			}
			Scene novaCena = new Scene(raiz, 1100, 740);
			palcoPrincipal.setTitle("SGFP - Lançamentos Financeiros");
			palcoPrincipal.setScene(novaCena);
			palcoPrincipal.centerOnScreen();
			palcoPrincipal.show();
		} catch (Exception e) {
			System.getLogger(NavegadorCenas.class.getName())
					.log(System.Logger.Level.ERROR, "Erro ao carregar lançamentos da conta", e);
		}
	}

	public static void irParaRecorrencias() {
		if (!Sessao.getInstancia().isAutenticado()) {
			irParaAcessoProtegido(NavegadorCenas::irParaRecorrencias);
			return;
		}
		trocarCena("/br/unesp/fct/sgfp/recorrencias-view.fxml", "SGFP - Recorrências Mensais", 1060, 720);
	}

	private static void trocarCena(String caminhoFxml, String titulo, double largura, double altura) {
		if (palcoPrincipal == null) {
			return; // Em execução de testes headless, não faz nada
		}

		try {
			FXMLLoader loader = new FXMLLoader(NavegadorCenas.class.getResource(caminhoFxml));
			Parent raiz = loader.load();
			Scene novaCena = new Scene(raiz, largura, altura);

			palcoPrincipal.setTitle(titulo);
			palcoPrincipal.setScene(novaCena);
			palcoPrincipal.centerOnScreen();
			palcoPrincipal.show();
		} catch (Exception e) {
			System.getLogger(NavegadorCenas.class.getName())
					.log(System.Logger.Level.ERROR, "Erro ao carregar FXML [" + caminhoFxml + "]", e);
		}
	}

}

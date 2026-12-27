package br.unesp.fct.sgfp.view;

import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.Optional;

/**
 * Caixa de diálogo para recuperação segura de senha.
 * Solicita a resposta da pergunta de segurança, a nova senha e sua confirmação
 * sem revelar previamente se o nome de usuário existe (RF1.8, RNF1.1).
 */
public class InputEdicaoSenha {

	public record DadosRecuperacao(String respostaSeguranca, String novaSenha, String confirmacaoSenha) {
	}

	private String novaSenha;
	private String confirmacaoSenha;
	private String respostaSeguranca;
	private boolean cancelado;

	public InputEdicaoSenha() {
	}

	public InputEdicaoSenha(String novaSenha) {
		this.novaSenha = novaSenha;
		this.confirmacaoSenha = novaSenha;
	}

	public void setNovaSenha(String novaSenha) {
		this.novaSenha = novaSenha;
		if (this.confirmacaoSenha == null) {
			this.confirmacaoSenha = novaSenha;
		}
	}

	public void setConfirmacaoSenha(String confirmacaoSenha) {
		this.confirmacaoSenha = confirmacaoSenha;
	}

	public void setRespostaSeguranca(String respostaSeguranca) {
		this.respostaSeguranca = respostaSeguranca;
	}

	public void setCancelado(boolean cancelado) {
		this.cancelado = cancelado;
	}

	/**
	 * Compatibilidade com o método original do Diagrama de Colaboração.
	 */
	public String editarSenha() {
		DadosRecuperacao dados = solicitarDadosRecuperacao(null);
		return dados != null ? dados.novaSenha() : "";
	}

	/**
	 * Captura resposta de segurança, nova senha e confirmação (via diálogo JavaFX ou valores programáticos em testes headless).
	 * Retorna {@code null} se o usuário cancelar a operação.
	 */
	public DadosRecuperacao solicitarDadosRecuperacao(String perguntaSeguranca) {
		if (cancelado) {
			return null;
		}
		if (this.novaSenha != null || this.respostaSeguranca != null) {
			String conf = this.confirmacaoSenha != null ? this.confirmacaoSenha : this.novaSenha;
			return new DadosRecuperacao(
					this.respostaSeguranca != null ? this.respostaSeguranca : "",
					this.novaSenha != null ? this.novaSenha : "",
					conf != null ? conf : "");
		}

		try {
			Dialog<DadosRecuperacao> dialog = new Dialog<>();
			dialog.setTitle("Redefinir Senha");
			dialog.setHeaderText("Verificação de Segurança e Redefinição de Senha");

			ButtonType btnConfirmar = new ButtonType("Redefinir Senha", ButtonBar.ButtonData.OK_DONE);
			dialog.getDialogPane().getButtonTypes().addAll(btnConfirmar, ButtonType.CANCEL);

			VBox content = new VBox(10);
			content.setPadding(new Insets(12));

			String textoPergunta = (perguntaSeguranca != null && !perguntaSeguranca.isBlank())
					? "Pergunta de segurança: " + perguntaSeguranca
					: "Informe sua resposta de segurança cadastrada:";
			Label lblPergunta = new Label(textoPergunta);
			lblPergunta.setWrapText(true);
			TextField campoResposta = new TextField();
			campoResposta.setPromptText("Digite a resposta de segurança");

			Label lblNovaSenha = new Label("Nova senha (4 a 18 caracteres, sem espaços):");
			PasswordField campoNovaSenha = new PasswordField();
			campoNovaSenha.setPromptText("Digite a nova senha");

			Label lblConfirmacao = new Label("Confirme a nova senha:");
			PasswordField campoConfirmacao = new PasswordField();
			campoConfirmacao.setPromptText("Repita a nova senha");

			content.getChildren().addAll(
					lblPergunta, campoResposta,
					lblNovaSenha, campoNovaSenha,
					lblConfirmacao, campoConfirmacao
			);
			dialog.getDialogPane().setContent(content);

			dialog.setResultConverter(btn -> {
				if (btn == btnConfirmar) {
					return new DadosRecuperacao(
							campoResposta.getText(),
							campoNovaSenha.getText(),
							campoConfirmacao.getText());
				}
				return null;
			});

			Optional<DadosRecuperacao> result = dialog.showAndWait();
			return result.orElse(null);
		} catch (Exception | Error t) {
			return null;
		}
	}

}

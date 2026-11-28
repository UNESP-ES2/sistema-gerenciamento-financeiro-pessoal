package br.unesp.fct.sgfp;

import br.unesp.fct.sgfp.model.RepositorioDeCredenciais;
import br.unesp.fct.sgfp.model.Sessao;
import br.unesp.fct.sgfp.view.NavegadorCenas;
import javafx.application.Application;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Ponto de entrada da aplicação desktop SGFP em JavaFX.
 * Aplica a regra de abertura do protótipo da gerência (RF1.3, RF2.1, RN01, RNF1.1):
 * sem perfil local abre a apresentação pública; com perfil abre a autenticação mantendo opção pública.
 */
public class SgfpApplication extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        NavegadorCenas.setPalcoPrincipal(stage);

        if (Sessao.getInstancia().isAutenticado()) {
            NavegadorCenas.irParaDashboard();
        } else if (new RepositorioDeCredenciais().verificarExistenciaPerfil()) {
            NavegadorCenas.irParaLogin();
        } else {
            NavegadorCenas.irParaDashboard();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}

import { api } from '../api.js';
import { ligarFormulario } from '../formulario.js';

const formulario = document.getElementById('formulario');
const volta = new URLSearchParams(location.search).get('volta');

/*
  Só volta para páginas conhecidas. Sem essa lista, um link malicioso como
  entrar.html?volta=https://site-falso levaria a pessoa para fora após o login.
*/
function destino() {
  const [pagina, parametros] = (volta ?? '').split('?');
  const conhecidas = ['painel.html', 'cobrancas.html', 'clientes.html', 'conta.html'];
  if (!conhecidas.includes(pagina)) return 'painel.html';
  return parametros ? `${pagina}?${parametros}` : pagina;
}

if (volta) {
  const aviso = document.getElementById('aviso');
  aviso.textContent = 'Entre na sua conta para continuar.';
  aviso.hidden = false;
}

ligarFormulario(formulario, {
  textoEnviando: 'Entrando…',
  lerDados: () => ({ email: formulario.email.value.trim(), senha: formulario.senha.value }),
  validar({ email, senha }) {
    const erros = {};
    if (!email) erros.email = 'Informe seu e-mail.';
    if (!senha) erros.senha = 'Informe sua senha.';
    return erros;
  },
  enviar: api.entrar,
  aoConcluir: () => location.replace(destino()),
});

try {
  if (await api.contaSeLogado()) location.replace(destino());
} catch (erro) {
  // Sem resposta agora, a pessoa ainda pode tentar entrar e verá o erro no formulário.
  console.warn('Não foi possível verificar a sessão.', erro);
}

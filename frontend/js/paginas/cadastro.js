import { api } from '../api.js';
import { emailValido, ERRO_EMAIL, ligarFormulario } from '../formulario.js';

const formulario = document.getElementById('formulario');

ligarFormulario(formulario, {
  textoEnviando: 'Criando conta…',
  // A senha vai como foi digitada: espaços fazem parte dela.
  lerDados: () => ({
    nome: formulario.nome.value.trim(),
    email: formulario.email.value.trim(),
    senha: formulario.senha.value,
  }),
  validar({ nome, email, senha }) {
    const erros = {};
    if (!nome) erros.nome = 'Informe seu nome.';
    if (!emailValido(email)) erros.email = ERRO_EMAIL;
    if (senha.length < 8) erros.senha = 'A senha precisa ter pelo menos 8 caracteres.';
    // O limite do servidor é em bytes, e letra com acento ocupa dois.
    else if (new TextEncoder().encode(senha).length > 72) erros.senha = 'A senha passou do limite de 72 caracteres (letras com acento contam em dobro).';
    return erros;
  },
  enviar: api.criarConta, // o cadastro já deixa a pessoa logada
  aoConcluir: () => location.replace('painel.html'),
});

try {
  if (await api.contaSeLogado()) location.replace('painel.html');
} catch (erro) {
  // Sem resposta agora, o formulário continua utilizável e mostrará o erro ao enviar.
  console.warn('Não foi possível verificar a sessão.', erro);
}

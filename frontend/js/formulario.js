// Comportamento comum a todos os formulários: validar, enviar e mostrar erros.
import { comBotaoOcupado, textoDoErro } from './interface.js';

function mostrarErroDoCampo(formulario, nome, mensagem) {
  const campo = formulario.elements[nome];
  const paragrafo = document.getElementById(`erro-${nome}`);
  if (!campo || !paragrafo) return false;
  campo.setAttribute('aria-invalid', String(Boolean(mensagem)));
  paragrafo.textContent = mensagem;
  paragrafo.hidden = !mensagem;
  return true;
}

export function limparErros(formulario) {
  for (const campo of formulario.elements) {
    if (campo.name) mostrarErroDoCampo(formulario, campo.name, '');
  }
  formulario.querySelector('[data-erro-geral]').hidden = true;
}

function mostrarErros(formulario, erros, mensagemGeral) {
  const semLugar = Object.entries(erros)
    .filter(([nome, mensagem]) => !mostrarErroDoCampo(formulario, nome, mensagem))
    .map(([, mensagem]) => mensagem);
  const primeiroInvalido = formulario.querySelector('[aria-invalid="true"]');

  // O aviso geral só aparece quando nenhum campo explica o problema.
  if (!primeiroInvalido || semLugar.length) {
    const geral = formulario.querySelector('[data-erro-geral]');
    geral.textContent = [mensagemGeral, ...semLugar].filter(Boolean).join(' ');
    geral.hidden = false;
    if (!primeiroInvalido) geral.focus();
  }
  primeiroInvalido?.focus();
}

/*
  lerDados:  devolve o corpo da requisição
  validar:   devolve { campo: mensagem }; vazio quando está tudo certo
  enviar:    chama a API
  aoConcluir: recebe a resposta
  Se algo falhar, o que foi digitado continua no formulário.
*/
export function ligarFormulario(formulario, { lerDados, validar, enviar, aoConcluir, textoEnviando }) {
  const botao = formulario.querySelector('[type="submit"]');
  formulario.addEventListener('submit', async (evento) => {
    evento.preventDefault();
    if (botao.disabled) return;
    limparErros(formulario);

    const dados = lerDados();
    const erros = validar(dados);
    if (Object.keys(erros).length) {
      mostrarErros(formulario, erros);
      return;
    }
    try {
      const resposta = await comBotaoOcupado(botao, textoEnviando, () => enviar(dados));
      aoConcluir(resposta);
    } catch (erro) {
      mostrarErros(formulario, erro.erros ?? {}, textoDoErro(erro));
    }
  });
}

// Validações repetidas. O servidor confere tudo de novo; aqui é só para ajudar.
export const emailValido = (email) => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
export const ERRO_EMAIL = 'Escreva o e-mail completo, como nome@dominio.com.';

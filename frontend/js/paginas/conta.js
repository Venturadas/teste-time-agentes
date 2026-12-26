import { api } from '../api.js';
import { ligarFormulario, limparErros } from '../formulario.js';
import { avisar, comBotaoOcupado, criar, prepararDialogo, recarregarAoVoltar, regiaoComDados, textoDoErro } from '../interface.js';

const dialogo = document.getElementById('dialogo-exclusao');
const formulario = document.getElementById('formulario');

async function sair(evento) {
  try {
    await comBotaoOcupado(evento.currentTarget, 'Saindo…', api.sair);
    location.replace('index.html');
  } catch (erro) {
    avisar(textoDoErro(erro), { erro: true });
  }
}

function abrirExclusao() {
  formulario.reset();
  limparErros(formulario);
  dialogo.showModal();
  formulario.senha.focus();
}

const carregar = regiaoComDados(document.getElementById('conta'), {
  buscar: api.minhaConta,
  desenhar: ({ nome, email }) => [
    criar('section', { class: 'bloco' },
      criar('h2', {}, nome),
      criar('p', {}, email),
      criar('button', { class: 'botao', type: 'button', aoClicar: sair }, 'Sair da conta')),
    criar('section', { class: 'bloco' },
      criar('h2', {}, 'Excluir conta'),
      criar('p', {}, 'Apaga sua conta, seus clientes e suas cobranças de uma vez. Não dá para desfazer.'),
      criar('button', { class: 'botao botao--perigo', type: 'button', aoClicar: abrirExclusao }, 'Excluir minha conta')),
  ],
});

ligarFormulario(formulario, {
  textoEnviando: 'Excluindo…',
  lerDados: () => ({ senha: formulario.senha.value }),
  validar: ({ senha }) => (senha ? {} : { senha: 'Digite sua senha.' }),
  enviar: ({ senha }) => api.excluirConta(senha),
  aoConcluir: () => location.replace('index.html?aviso=conta-excluida'),
});

prepararDialogo(dialogo);
recarregarAoVoltar();
carregar();

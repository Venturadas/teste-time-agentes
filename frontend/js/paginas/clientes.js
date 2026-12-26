import { api } from '../api.js';
import { formatarTelefone, telefoneParaEditar } from '../formato.js';
import { emailValido, ERRO_EMAIL, ligarFormulario, limparErros } from '../formulario.js';
import {
  avisar, confirmar, corrigirPagina, criar, estado, idDaUrl, limparDaUrl, oculto,
  paginacao, paginaDaUrl, prepararDialogo, recarregarAoVoltar, regiaoComDados, textoDoErro,
} from '../interface.js';

const regiao = document.getElementById('lista');
const dialogo = document.getElementById('dialogo-cliente');
const titulo = document.getElementById('titulo-dialogo');
const formulario = document.getElementById('formulario');
const campoBusca = document.getElementById('busca');

// A busca é um formulário GET comum: o termo fica na URL e o link pode ser guardado.
const busca = (new URLSearchParams(location.search).get('busca') ?? '').trim().slice(0, 100);
campoBusca.value = busca;

let idEmEdicao = null;

// Lista ---------------------------------------------------------------------

function criarCliente(cliente) {
  const contato = [cliente.telefone && formatarTelefone(cliente.telefone), cliente.email].filter(Boolean);
  const complemento = () => oculto(`: ${cliente.nome}`);
  return criar('li', { class: 'pessoa' },
    criar('div', {},
      criar('p', { class: 'pessoa-nome' }, cliente.nome),
      criar('p', { class: 'pessoa-contato' },
        ...(contato.length ? contato.map((texto) => criar('span', {}, texto)) : ['Sem telefone nem e-mail']))),
    criar('div', { class: 'acoes' },
      criar('a', { class: 'botao-texto', href: `cobrancas.html?nova=1&cliente=${cliente.id}` }, 'Nova cobrança', complemento()),
      criar('button', { class: 'botao-texto', type: 'button', aoClicar: () => abrir(cliente) }, 'Editar', complemento()),
      criar('button', { class: 'botao-texto', type: 'button', aoClicar: () => excluir(cliente) }, 'Excluir', complemento())));
}

function desenhar(pagina) {
  if (corrigirPagina(pagina)) return [];
  if (pagina.totalItens === 0 && busca) {
    return estado({
      titulo: `Nenhum cliente com “${busca}”`,
      texto: 'Confira os acentos ou procure por outra parte do nome.',
      acao: criar('a', { class: 'botao botao--contorno', href: 'clientes.html' }, 'Ver todos os clientes'),
    });
  }
  if (pagina.totalItens === 0) {
    return estado({
      titulo: 'Cadastre seu primeiro cliente',
      texto: 'Só o nome é obrigatório. Com o telefone, você cobra pelo WhatsApp.',
      acao: criar('button', { class: 'botao', type: 'button', aoClicar: () => abrir() }, 'Cadastrar cliente'),
    });
  }
  return [
    criar('p', { class: 'contagem' },
      `${pagina.totalItens} ${pagina.totalItens === 1 ? 'cliente' : 'clientes'}${busca ? ` com “${busca}”. ` : ''}`,
      busca && criar('a', { href: 'clientes.html' }, 'Limpar busca')),
    criar('ul', { class: 'talao' }, ...pagina.itens.map(criarCliente)),
    paginacao(pagina),
  ];
}

const carregar = regiaoComDados(regiao, {
  buscar: () => api.listarClientes({ busca, pagina: paginaDaUrl() }),
  desenhar,
});

function excluir(cliente) {
  confirmar({
    titulo: 'Excluir cliente?',
    texto: `${cliente.nome} será apagado da sua lista. Não dá para desfazer.`,
    acao: 'Excluir cliente',
    executar: () => api.excluirCliente(cliente.id),
    async aoConcluir() {
      avisar('Cliente excluído.');
      await carregar();
      regiao.focus();
    },
  });
}

// Formulário ------------------------------------------------------------------

function abrir(cliente = null) {
  idEmEdicao = cliente?.id ?? null;
  titulo.textContent = cliente ? 'Editar cliente' : 'Novo cliente';
  formulario.reset();
  limparErros(formulario);
  if (cliente) {
    formulario.nome.value = cliente.nome;
    formulario.telefone.value = telefoneParaEditar(cliente.telefone);
    formulario.email.value = cliente.email ?? '';
  }
  dialogo.showModal();
  formulario.nome.focus();
}

ligarFormulario(formulario, {
  textoEnviando: 'Salvando…',
  lerDados: () => ({
    nome: formulario.nome.value.trim(),
    telefone: formulario.telefone.value.trim() || null,
    email: formulario.email.value.trim() || null,
  }),
  validar({ nome, telefone, email }) {
    const erros = {};
    if (!nome) erros.nome = 'Informe o nome do cliente.';
    // As regras de DDI ficam no servidor; aqui só se pega o engano mais comum.
    if (telefone && (!/^\+?[\d\s().-]+$/.test(telefone) || telefone.replace(/\D/g, '').length < 8)) {
      erros.telefone = 'Informe o telefone com DDD, como (11) 98765-4321.';
    }
    if (email && !emailValido(email)) erros.email = ERRO_EMAIL;
    return erros;
  },
  enviar: (dados) => api.salvarCliente(idEmEdicao, dados),
  async aoConcluir() {
    dialogo.close();
    avisar(idEmEdicao ? 'Cliente atualizado.' : 'Cliente cadastrado.');
    await carregar();
    regiao.focus({ preventScroll: true });
  },
});

// Início ------------------------------------------------------------------------

prepararDialogo(dialogo);
recarregarAoVoltar();
document.getElementById('novo-cliente').addEventListener('click', () => abrir());
carregar();

// Outras telas mandam para cá com ?novo=1 ou ?editar=7.
const idParaEditar = idDaUrl('editar');
const abrirNovo = new URLSearchParams(location.search).has('novo');
limparDaUrl('novo', 'editar');
if (abrirNovo) abrir();
if (idParaEditar) {
  try {
    abrir(await api.obterCliente(idParaEditar));
  } catch (erro) {
    avisar(textoDoErro(erro), { erro: true });
  }
}

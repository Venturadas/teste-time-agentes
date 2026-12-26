import { api } from '../api.js';
import { criarCobranca, focarItem } from '../cobranca.js';
import { formatarNumero, lerValor } from '../formato.js';
import { ligarFormulario, limparErros } from '../formulario.js';
import {
  avisar, corrigirPagina, criar, estado, idDaUrl, limparDaUrl,
  paginacao, paginaDaUrl, prepararDialogo, recarregarAoVoltar, regiaoComDados, textoDoErro,
} from '../interface.js';

const regiao = document.getElementById('lista');
const dialogo = document.getElementById('dialogo-cobranca');
const titulo = document.getElementById('titulo-dialogo');
const formulario = document.getElementById('formulario');
const seletor = formulario.clienteId;
const campoFiltro = document.getElementById('filtro-cliente');
const resultadoFiltro = document.getElementById('resultado-filtro');

// Filtro por situação: vem da URL, então cada filtro é um link compartilhável. -----

const pedida = new URLSearchParams(location.search).get('situacao') ?? '';
const situacao = ['PAGA', 'ATRASADA', 'PENDENTE'].includes(pedida) ? pedida : '';
document.querySelector(`#filtros [data-situacao="${situacao}"]`).setAttribute('aria-current', 'true');

const VAZIO_POR_SITUACAO = {
  ATRASADA: ['Nenhuma cobrança atrasada', 'Quando uma cobrança passar do vencimento sem pagamento, ela aparece aqui.'],
  PENDENTE: ['Nenhuma cobrança pendente', 'As cobranças que ainda vão vencer aparecem aqui.'],
  PAGA: ['Nenhuma cobrança paga', 'Quando receber, use “Marcar como paga” e ela passa para cá.'],
};

// Lista ---------------------------------------------------------------------------

function desenhar(pagina) {
  if (corrigirPagina(pagina)) return [];
  if (pagina.totalItens === 0 && situacao) {
    const [tituloVazio, texto] = VAZIO_POR_SITUACAO[situacao];
    return estado({
      titulo: tituloVazio,
      texto,
      acao: criar('a', { class: 'botao botao--contorno', href: 'cobrancas.html' }, 'Ver todas as cobranças'),
    });
  }
  if (pagina.totalItens === 0) {
    return estado({
      titulo: 'Anote sua primeira cobrança',
      texto: 'Informe o cliente, o que foi feito, o valor e o vencimento. O Cobraí avisa aqui quando atrasar.',
      acao: criar('button', { class: 'botao', type: 'button', aoClicar: () => abrir() }, 'Anotar cobrança'),
    });
  }
  return [
    criar('p', { class: 'contagem' }, `${pagina.totalItens} ${pagina.totalItens === 1 ? 'cobrança' : 'cobranças'}`),
    criar('ul', { class: 'talao' }, ...pagina.itens.map((item) => criarCobranca(item, { aoMudar, aoEditar: abrir }))),
    paginacao(pagina),
  ];
}

const carregar = regiaoComDados(regiao, {
  buscar: () => api.listarCobrancas({ situacao, pagina: paginaDaUrl() }),
  desenhar,
});

async function aoMudar(id) {
  await carregar();
  focarItem(regiao, id);
}

// Formulário ------------------------------------------------------------------------

let emEdicao = null;         // cobrança sendo editada, ou null
let clientePreferido = null; // cliente que já deve vir escolhido

function preencherClientes(clientes, escolhido) {
  // O escolhido pode não estar entre os 100 primeiros; nesse caso entra no topo.
  const lista = escolhido && !clientes.some(({ id }) => id === escolhido.id) ? [escolhido, ...clientes] : clientes;
  seletor.replaceChildren(
    criar('option', { value: '' }, 'Escolha o cliente'),
    ...lista.map(({ id, nome }) => criar('option', { value: id }, nome)));
  seletor.value = escolhido?.id ?? '';
}

// O formulário só aparece quando a lista de clientes estiver pronta.
const prepararFormulario = regiaoComDados(document.getElementById('preparo'), {
  buscar: () => api.listarClientes({ tamanho: 100 }),
  desenhar({ itens, totalItens }) {
    if (totalItens === 0) {
      return estado({
        titulo: 'Primeiro, um cliente',
        texto: 'Toda cobrança pertence a um cliente. Cadastre o primeiro e volte para anotar.',
        acao: criar('a', { class: 'botao', href: 'clientes.html?novo=1' }, 'Cadastrar cliente'),
      });
    }
    preencherClientes(itens, clientePreferido);
    document.getElementById('campo-filtro').hidden = totalItens <= itens.length;
    resultadoFiltro.textContent = `A lista abaixo mostra ${itens.length} de ${totalItens} clientes.`;
    formulario.hidden = false;
    (clientePreferido ? formulario.descricao : seletor).focus();
    return [];
  },
});

function abrir(cobranca = null, cliente = null) {
  emEdicao = cobranca;
  clientePreferido = cobranca?.cliente ?? cliente;
  titulo.textContent = cobranca ? 'Editar cobrança' : 'Nova cobrança';
  formulario.reset();
  formulario.hidden = true;
  limparErros(formulario);
  if (cobranca) {
    formulario.descricao.value = cobranca.descricao;
    formulario.valor.value = formatarNumero(cobranca.valor);
    formulario.vencimento.value = cobranca.vencimento;
  }
  dialogo.showModal();
  titulo.focus();
  prepararFormulario();
}

// Com mais de 100 clientes, o campo "Procurar cliente" busca no servidor.
let relogioDoFiltro;
let ultimoFiltro = 0;
campoFiltro.addEventListener('input', () => {
  clearTimeout(relogioDoFiltro);
  // Espera a pessoa parar de digitar para não fazer um pedido por letra.
  relogioDoFiltro = setTimeout(async () => {
    const esteFiltro = ++ultimoFiltro;
    try {
      const { itens, totalItens } = await api.listarClientes({ busca: campoFiltro.value.trim(), tamanho: 100 });
      if (esteFiltro !== ultimoFiltro) return;
      const opcao = seletor.selectedOptions[0];
      preencherClientes(itens, opcao?.value ? { id: Number(opcao.value), nome: opcao.textContent } : null);
      resultadoFiltro.textContent = totalItens === 0
        ? 'Nenhum cliente com esse nome.'
        : `A lista abaixo mostra ${itens.length} de ${totalItens} clientes encontrados.`;
    } catch (erro) {
      if (esteFiltro === ultimoFiltro) resultadoFiltro.textContent = textoDoErro(erro);
    }
  }, 300);
});

ligarFormulario(formulario, {
  textoEnviando: 'Salvando…',
  lerDados: () => ({
    clienteId: Number(seletor.value) || null,
    descricao: formulario.descricao.value.trim(),
    valor: lerValor(formulario.valor.value),
    vencimento: formulario.vencimento.value,
  }),
  validar({ clienteId, descricao, valor, vencimento }) {
    const erros = {};
    if (!clienteId) erros.clienteId = 'Escolha o cliente.';
    if (!descricao) erros.descricao = 'Descreva o que está sendo cobrado.';
    if (valor === null) erros.valor = 'Escreva o valor assim: 1.500,00.';
    else if (valor < 0.01) erros.valor = 'O valor deve ser maior que zero.';
    else if (valor > 9_999_999.99) erros.valor = 'O valor máximo é R$ 9.999.999,99.';
    if (!vencimento) erros.vencimento = 'Informe uma data válida.';
    else if (vencimento < '2000-01-01' || vencimento > '2100-12-31') erros.vencimento = 'Use uma data entre 2000 e 2100.';
    return erros;
  },
  enviar: (dados) => api.salvarCobranca(emEdicao?.id, dados),
  async aoConcluir(salva) {
    dialogo.close();
    avisar(emEdicao ? 'Cobrança atualizada.' : 'Cobrança salva.');
    await aoMudar(salva.id);
  },
});

// Início ------------------------------------------------------------------------------

prepararDialogo(dialogo);
recarregarAoVoltar();
document.getElementById('nova-cobranca').addEventListener('click', () => abrir());
carregar();

// Outras telas mandam para cá com ?nova=1 e, às vezes, ?cliente=7.
const abrirNova = new URLSearchParams(location.search).has('nova');
const idDoCliente = idDaUrl('cliente');
limparDaUrl('nova', 'cliente');
if (abrirNova) {
  try {
    abrir(null, idDoCliente ? await api.obterCliente(idDoCliente) : null);
  } catch (erro) {
    avisar(textoDoErro(erro), { erro: true });
  }
}

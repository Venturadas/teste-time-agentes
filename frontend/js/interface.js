// Peças de tela usadas em mais de uma página.
import { ErroApi } from './api.js';

/*
  Cria um elemento. Textos entram por append(), que gera nós de texto:
  um nome como "<script>" aparece escrito e nunca é executado.
*/
export function criar(tag, atributos = {}, ...filhos) {
  const elemento = document.createElement(tag);
  for (const [nome, valor] of Object.entries(atributos)) {
    if (nome === 'aoClicar') elemento.addEventListener('click', valor);
    else elemento.setAttribute(nome, valor);
  }
  elemento.append(...filhos.filter((filho) => filho != null));
  return elemento;
}

export const oculto = (texto) => criar('span', { class: 'oculto' }, texto);

export function textoDoErro(erro) {
  if (erro instanceof ErroApi) return erro.message;
  console.error(erro); // defeito nosso: precisa aparecer para quem desenvolve
  return 'Algo deu errado nesta tela. Recarregue a página.';
}

export function estado({ titulo, texto, acao, tipo = 'vazio' }) {
  return criar('div', { class: `estado estado--${tipo}` },
    criar('h2', {}, titulo), criar('p', {}, texto), acao);
}

/*
  Cuida dos estados de uma área com dados: carregando, erro e conteúdo
  (o vazio é decidido por quem desenha). Devolve a função que carrega e recarrega.
*/
export function regiaoComDados(elemento, { buscar, desenhar }) {
  let ultimaVez = 0;
  let temConteudo = false;

  return async function carregar() {
    const estaVez = ++ultimaVez;
    elemento.setAttribute('aria-busy', 'true');
    // Ao recarregar, mantém o que já está na tela para ela não piscar.
    if (!temConteudo) {
      elemento.replaceChildren(criar('div', { class: 'estado' }, criar('p', { role: 'status' }, 'Carregando…')));
    }
    try {
      const dados = await buscar();
      if (estaVez !== ultimaVez) return; // chegou depois de um pedido mais novo
      elemento.replaceChildren(...[desenhar(dados)].flat().filter(Boolean));
      temConteudo = true;
    } catch (erro) {
      if (estaVez !== ultimaVez) return;
      temConteudo = false;
      const tentar = criar('button', { class: 'botao', type: 'button', aoClicar: () => { elemento.focus(); carregar(); } }, 'Tentar de novo');
      const aviso = estado({ tipo: 'erro', titulo: 'Não deu para carregar', texto: textoDoErro(erro), acao: tentar });
      aviso.setAttribute('role', 'alert');
      elemento.replaceChildren(aviso);
    }
    elemento.setAttribute('aria-busy', 'false');
  };
}

// Aviso rápido. O de sucesso some sozinho; o de erro espera a pessoa fechar.
const areaDeRecados = criar('div', { 'aria-live': 'polite' });
document.body.append(areaDeRecados);
let relogioDoRecado;

export function avisar(texto, { erro = false } = {}) {
  clearTimeout(relogioDoRecado);
  const fechar = () => areaDeRecados.replaceChildren();
  areaDeRecados.replaceChildren(criar('div', { class: `recado${erro ? ' recado--erro' : ''}` },
    criar('p', {}, texto),
    criar('button', { class: 'botao-texto', type: 'button', aoClicar: fechar }, 'Fechar')));
  if (!erro) relogioDoRecado = setTimeout(fechar, 6000);
}

/*
  Desativa um botão enquanto a tarefa roda, para não enviar duas vezes.
  O atributo aria-busy também impede fechar a janela no meio do envio.
*/
export async function comBotaoOcupado(botao, texto, tarefa) {
  const original = [...botao.childNodes];
  const janela = botao.closest('dialog');
  botao.disabled = true;
  botao.replaceChildren(texto);
  janela?.setAttribute('aria-busy', 'true');
  try {
    return await tarefa();
  } finally {
    botao.disabled = false;
    botao.replaceChildren(...original);
    janela?.removeAttribute('aria-busy');
  }
}

// Esc e "Cancelar" fecham a janela, menos durante um envio.
export function prepararDialogo(dialogo) {
  const ocupado = () => dialogo.getAttribute('aria-busy') === 'true';
  dialogo.addEventListener('cancel', (evento) => { if (ocupado()) evento.preventDefault(); });
  // O navegador força o fechamento no segundo Esc seguido; por isso barra a tecla também.
  dialogo.addEventListener('keydown', (evento) => { if (evento.key === 'Escape' && ocupado()) evento.preventDefault(); });
  dialogo.addEventListener('click', (evento) => {
    if (evento.target.closest('[data-fechar]') && !ocupado()) dialogo.close();
  });
}

/*
  Janela de confirmação para exclusões. "executar" roda com a janela aberta:
  se falhar, o motivo aparece ali mesmo. "aoConcluir" roda depois de fechá-la,
  porque ao fechar o navegador mexe no foco.
*/
export function confirmar({ titulo, texto, acao, executar, aoConcluir }) {
  const erro = criar('p', { class: 'erro-geral', role: 'alert', hidden: '' });
  const cancelar = criar('button', { class: 'botao botao--contorno', type: 'button', 'data-fechar': '' }, 'Cancelar');
  const botao = criar('button', { class: 'botao botao--perigo', type: 'button' }, acao);
  const dialogo = criar('dialog', { class: 'perigo', 'aria-labelledby': 'titulo-confirmacao', 'aria-describedby': 'texto-confirmacao' },
    criar('h2', { id: 'titulo-confirmacao' }, titulo),
    criar('p', { id: 'texto-confirmacao' }, texto),
    erro,
    criar('div', { class: 'dialogo-acoes' }, cancelar, botao));

  botao.addEventListener('click', async () => {
    erro.hidden = true;
    try {
      await comBotaoOcupado(botao, 'Excluindo…', executar);
    } catch (falha) {
      erro.textContent = textoDoErro(falha);
      erro.hidden = false;
      cancelar.focus();
      return;
    }
    dialogo.close();
    aoConcluir();
  });
  dialogo.addEventListener('close', () => dialogo.remove());
  prepararDialogo(dialogo);
  document.body.append(dialogo);
  dialogo.showModal();
  cancelar.focus(); // a opção segura vem primeiro
}

// Links de página: endereços de verdade, então "voltar" e compartilhar funcionam.
export function paginacao({ pagina, totalPaginas }) {
  if (totalPaginas <= 1) return null;
  const link = (destino, texto) => criar('a', { class: 'botao botao--contorno', href: enderecoCom({ pagina: destino }) }, texto);
  return criar('nav', { class: 'paginacao', 'aria-label': 'Páginas' },
    pagina > 0 ? link(pagina - 1, 'Anterior') : null,
    criar('span', {}, oculto('Página '), `${pagina + 1} de ${totalPaginas}`),
    pagina + 1 < totalPaginas ? link(pagina + 1, 'Próxima') : null);
}

// Endereço atual com outros parâmetros. Na URL a primeira página é 1; na API, 0.
export function enderecoCom({ pagina }) {
  const parametros = new URLSearchParams(location.search);
  if (pagina > 0) parametros.set('pagina', pagina + 1);
  else parametros.delete('pagina');
  return `${location.pathname}?${parametros}`;
}

export function paginaDaUrl() {
  const pagina = Number(new URLSearchParams(location.search).get('pagina'));
  return Number.isInteger(pagina) && pagina >= 1 && pagina <= 100_001 ? pagina - 1 : 0;
}

// Se a última página ficou vazia (por exemplo, após excluir), vai para a última que existe.
export function corrigirPagina({ itens, totalItens, totalPaginas }) {
  if (itens.length > 0 || totalItens === 0) return false;
  location.replace(enderecoCom({ pagina: totalPaginas - 1 }));
  return true;
}

// Lê um id da URL (?editar=7). Devolve null se não for um inteiro positivo.
export function idDaUrl(nome) {
  const texto = new URLSearchParams(location.search).get(nome) ?? '';
  return /^[1-9]\d{0,18}$/.test(texto) ? texto : null;
}

// Tira da URL os parâmetros que só servem para abrir uma janela, para F5 não reabri-la.
export function limparDaUrl(...nomes) {
  const parametros = new URLSearchParams(location.search);
  nomes.forEach((nome) => parametros.delete(nome));
  const resto = parametros.toString();
  history.replaceState(null, '', location.pathname + (resto ? `?${resto}` : ''));
}

/*
  O navegador pode guardar a página inteira e mostrá-la no "voltar", até depois
  de sair da conta. Recarregar garante que os dados sejam de quem está logado.
*/
export function recarregarAoVoltar() {
  addEventListener('pageshow', (evento) => { if (evento.persisted) location.reload(); });
}

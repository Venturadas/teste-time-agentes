/*
  Único lugar que conversa com o servidor. As telas chamam as funções de "api"
  e só precisam tratar um tipo de falha: ErroApi.
*/
const BASE = 'api/v1';
const ESPERA_MAXIMA_MS = 20_000;

export class ErroApi extends Error {
  constructor(mensagem, { codigo = 'DESCONHECIDO', status = 0, erros = {} } = {}) {
    super(mensagem);
    this.codigo = codigo;
    this.status = status;
    this.erros = erros; // mapa: nome do campo -> mensagem
  }
}

// Lido na hora de cada escrita: o servidor troca o token no login e no logout.
function tokenCsrf() {
  const par = document.cookie.split('; ').find((item) => item.startsWith('XSRF-TOKEN='));
  return par ? decodeURIComponent(par.slice('XSRF-TOKEN='.length)) : null;
}

async function enviar(metodo, caminho, corpo) {
  const cabecalhos = { Accept: 'application/json, application/problem+json' };
  if (corpo !== undefined) cabecalhos['Content-Type'] = 'application/json';
  if (metodo !== 'GET') cabecalhos['X-XSRF-TOKEN'] = tokenCsrf() ?? '';

  try {
    return await fetch(`${BASE}${caminho}`, {
      method: metodo,
      headers: cabecalhos,
      body: corpo === undefined ? undefined : JSON.stringify(corpo),
      credentials: 'same-origin', // envia o cookie da sessão
      cache: 'no-store',
      signal: AbortSignal.timeout(ESPERA_MAXIMA_MS),
    });
  } catch (falha) {
    if (falha.name === 'TimeoutError') {
      // Numa escrita, o servidor pode ter salvado mesmo sem responder a tempo.
      const dica = metodo === 'GET' ? 'Tente de novo.' : 'Confira se foi salvo antes de repetir.';
      throw new ErroApi(`O servidor demorou para responder. ${dica}`, { codigo: 'TEMPO_ESGOTADO' });
    }
    throw new ErroApi('Sem conexão com o servidor. Confira sua internet e tente de novo.', { codigo: 'SEM_CONEXAO' });
  }
}

// Transforma o ProblemDetail do contrato em ErroApi.
async function lerErro(resposta) {
  // Um proxy no caminho pode responder HTML; aí vale a mensagem padrão do status.
  const problema = await resposta.json().catch(() => ({}));
  const padrao = {
    403: 'Não deu para confirmar o pedido. Recarregue a página e tente de novo.',
    404: 'Isso não existe mais. Atualize a página.',
    429: 'Muitas tentativas.',
  };
  let mensagem = problema.detail
    ?? padrao[resposta.status]
    ?? 'O servidor teve um problema. Tente de novo em instantes.';

  const segundos = Number(resposta.headers.get('Retry-After'));
  if (resposta.status === 429 && segundos > 0) {
    const minutos = Math.ceil(segundos / 60);
    mensagem = `Muitas tentativas. Tente de novo em ${minutos} ${minutos === 1 ? 'minuto' : 'minutos'}.`;
  }
  return new ErroApi(mensagem, {
    codigo: problema.codigo,
    status: resposta.status,
    erros: problema.erros ?? {},
  });
}

function irParaLogin() {
  const pagina = location.pathname.split('/').pop();
  const volta = encodeURIComponent(pagina + location.search);
  location.replace(`entrar.html?volta=${volta}`);
}

async function chamar(metodo, caminho, corpo, { redirecionar = true } = {}) {
  if (metodo !== 'GET' && !tokenCsrf()) await enviar('GET', '/csrf');

  let resposta = await enviar(metodo, caminho, corpo);
  let erro = resposta.ok ? null : await lerErro(resposta);

  // Token vencido: pega outro e repete uma única vez.
  if (erro?.codigo === 'CSRF_INVALIDO') {
    await enviar('GET', '/csrf');
    resposta = await enviar(metodo, caminho, corpo);
    erro = resposta.ok ? null : await lerErro(resposta);
  }

  if (erro?.codigo === 'NAO_AUTENTICADO' && redirecionar) {
    irParaLogin();
    // Nunca termina de propósito: a página já está mudando e não deve piscar um erro.
    return new Promise(() => {});
  }
  if (erro) throw erro;
  if (resposta.status === 204) return null;
  try {
    return await resposta.json();
  } catch {
    throw new ErroApi('O servidor respondeu algo inesperado. Tente de novo.', { status: resposta.status });
  }
}

// Monta "?a=1&b=2" sem os parâmetros vazios.
function consulta(parametros) {
  const usados = Object.entries(parametros).filter(([, valor]) => valor !== '' && valor != null);
  return usados.length ? `?${new URLSearchParams(usados)}` : '';
}

export const api = {
  // Devolve a conta ou null para visitante. O 401 aqui é esperado, não é falha.
  async contaSeLogado() {
    await enviar('GET', '/csrf');
    try {
      return await chamar('GET', '/contas/eu', undefined, { redirecionar: false });
    } catch (erro) {
      if (erro.codigo === 'NAO_AUTENTICADO') return null;
      throw erro;
    }
  },
  minhaConta: () => chamar('GET', '/contas/eu'),
  criarConta: (dados) => chamar('POST', '/contas', dados),
  excluirConta: (senha) => chamar('POST', '/contas/eu/exclusao', { senha }),
  entrar: (dados) => chamar('POST', '/sessoes', dados),
  sair: () => chamar('DELETE', '/sessoes/atual'),

  listarClientes: (filtros) => chamar('GET', `/clientes${consulta(filtros)}`),
  obterCliente: (id) => chamar('GET', `/clientes/${id}`),
  salvarCliente: (id, dados) => (id ? chamar('PUT', `/clientes/${id}`, dados) : chamar('POST', '/clientes', dados)),
  excluirCliente: (id) => chamar('DELETE', `/clientes/${id}`),

  listarCobrancas: (filtros) => chamar('GET', `/cobrancas${consulta(filtros)}`),
  salvarCobranca: (id, dados) => (id ? chamar('PUT', `/cobrancas/${id}`, dados) : chamar('POST', '/cobrancas', dados)),
  excluirCobranca: (id) => chamar('DELETE', `/cobrancas/${id}`),
  marcarPaga: (id) => chamar('PUT', `/cobrancas/${id}/pagamento`),
  reabrir: (id) => chamar('DELETE', `/cobrancas/${id}/pagamento`),

  painel: () => chamar('GET', '/painel'),
};

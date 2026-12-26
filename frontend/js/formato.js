// Conversões entre os dados do contrato e o que a pessoa lê ou digita.

const reais = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const numero = new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 2, useGrouping: false });
// A data vem sem hora. Lida e exibida em UTC, ela nunca "volta um dia" pelo fuso.
const dataCurta = new Intl.DateTimeFormat('pt-BR', { timeZone: 'UTC' });
const mesCurto = new Intl.DateTimeFormat('pt-BR', { month: 'short', timeZone: 'UTC' });
// O formato sueco é AAAA-MM-DD, igual ao do contrato.
const hojeEmSaoPaulo = new Intl.DateTimeFormat('sv-SE', { timeZone: 'America/Sao_Paulo' });

const UM_DIA_MS = 86_400_000;
const lerData = (iso) => new Date(`${iso}T00:00:00Z`);

export const formatarMoeda = (valor) => reais.format(valor);
export const formatarNumero = (valor) => numero.format(valor);
export const formatarData = (iso) => dataCurta.format(lerData(iso));

export function partesDaData(iso) {
  const [ano, , dia] = iso.split('-');
  return { ano, dia, mes: mesCurto.format(lerData(iso)).replace('.', '') };
}

const contarDias = (quantidade) => `${quantidade} ${quantidade === 1 ? 'dia' : 'dias'}`;

// Quem decide a situação é o servidor; aqui só se escreve a frase.
export function descreverSituacao({ situacao, vencimento, dataPagamento }) {
  if (situacao === 'PAGA') return `Paga em ${formatarData(dataPagamento)}`;

  const hoje = lerData(hojeEmSaoPaulo.format(new Date()));
  const dias = Math.round((lerData(vencimento) - hoje) / UM_DIA_MS);
  // Se o relógio do aparelho estiver errado, evita frases como "há -2 dias".
  if (situacao === 'ATRASADA') return dias < 0 ? `Atrasada há ${contarDias(-dias)}` : 'Atrasada';
  if (dias === 0) return 'Pendente, vence hoje';
  if (dias === 1) return 'Pendente, vence amanhã';
  return dias > 1 ? `Pendente, vence em ${contarDias(dias)}` : 'Pendente';
}

/*
  Entende "1500", "1.500", "1.500,00", "1500,5" e "1500.50".
  Devolve null quando não dá para ter certeza do valor.
*/
export function lerValor(texto) {
  const limpo = texto.replace(/R\$|\s/g, '');
  if (/^(\d+|\d{1,3}(\.\d{3})+)(,\d{1,2})?$/.test(limpo)) {
    return Number(limpo.replaceAll('.', '').replace(',', '.'));
  }
  return /^\d+\.\d{1,2}$/.test(limpo) ? Number(limpo) : null;
}

function separarNumeroBrasileiro(digitos) {
  const partes = digitos.match(/^55(\d{2})(\d{4,5})(\d{4})$/);
  return partes && `(${partes[1]}) ${partes[2]}-${partes[3]}`;
}

export const formatarTelefone = (digitos) => separarNumeroBrasileiro(digitos) ?? `+${digitos}`;

// No formulário o "+" é obrigatório: sem ele, um número estrangeiro viraria brasileiro.
export function telefoneParaEditar(digitos) {
  if (!digitos) return '';
  const nacional = separarNumeroBrasileiro(digitos);
  return nacional ? `+55 ${nacional}` : `+${digitos}`;
}

// Link do WhatsApp com a mensagem pronta. Quem envia é o usuário.
export function linkDoLembrete({ cliente, descricao, valor, vencimento, situacao }) {
  // O Intl usa espaço "duro" depois de R$; na mensagem, vai um espaço comum.
  const quantia = formatarMoeda(valor).replace(/\u00a0/g, ' ');
  const data = formatarData(vencimento);
  const mensagem = situacao === 'ATRASADA'
    ? `Olá, ${cliente.nome}! Tudo bem? A cobrança “${descricao}”, de ${quantia}, venceu em ${data} e ainda está em aberto por aqui. Consegue me dar um retorno? Se você já pagou, pode desconsiderar esta mensagem.`
    : `Olá, ${cliente.nome}! Tudo bem? Passando para lembrar da cobrança “${descricao}”, de ${quantia}, com vencimento em ${data}. Qualquer dúvida, é só me chamar. Agradeço desde já!`;
  return `https://wa.me/${cliente.telefone}?text=${encodeURIComponent(mensagem)}`;
}

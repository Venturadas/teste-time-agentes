import { api } from '../api.js';

if (new URLSearchParams(location.search).get('aviso') === 'conta-excluida') {
  const aviso = document.getElementById('aviso');
  aviso.textContent = 'Sua conta e todos os dados dela foram excluídos.';
  aviso.hidden = false;
}

// Quem já está logado ganha o caminho direto para o painel.
try {
  if (await api.contaSeLogado()) {
    const principal = document.getElementById('link-principal');
    principal.href = 'painel.html';
    principal.textContent = 'Ir para o painel';
    document.getElementById('link-entrar').hidden = true;
  }
} catch (erro) {
  // A página funciona sem essa resposta: os links de visitante continuam valendo.
  console.warn('Não foi possível verificar a sessão.', erro);
}

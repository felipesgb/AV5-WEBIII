"""Ensaio HTTP real e repetível. Usa apenas a biblioteca padrão do Python 3.10+."""
import datetime as dt
import json
import os
from pathlib import Path
import secrets
import string
import sys
import time
import urllib.error
import urllib.request
import urllib.parse
import uuid

ROOT = Path(__file__).resolve().parent.parent
env = {}
if (ROOT / '.env').exists():
    for line in (ROOT / '.env').read_text(encoding='utf-8-sig').splitlines():
        if '=' in line and not line.startswith('#'):
            key, value = line.split('=', 1)
            env[key] = value

SOURCE = os.environ.get('AUTOMANAGER_URL', 'http://127.0.0.1:8080').rstrip('/')
RESOURCES = ['clientes', 'funcionarios', 'catalogo', 'vendas', 'veiculos']
URLS = {name: os.environ.get(name.upper() + '_URL', f'http://127.0.0.1:{8081+i}').rstrip('/') for i, name in enumerate(RESOURCES)}
checks = 0
def request(base, path, token=None, body=None, method=None, expected=200):
    global checks
    headers = {'Accept': 'application/hal+json, application/json'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    if body is not None:
        headers['Content-Type'] = 'application/json'
    req = urllib.request.Request(base + path, json.dumps(body).encode() if body is not None else None, headers, method=method or ('POST' if body is not None else 'GET'))
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            status, payload, response_headers = r.status, r.read(), r.headers
    except urllib.error.HTTPError as e:
        status, payload, response_headers = e.code, e.read(), e.headers
    assert status == expected, f'{method or req.method} {path}: HTTP {status}, esperado {expected}; {payload.decode()[:250]}'
    checks += 1
    return json.loads(payload) if payload else None

def login(name, password):
    return request(SOURCE, '/auth/login', body={'nomeUsuario': name, 'senha': password})['token']

def main():
    password = os.environ.get('AUTOBOTS_ADMIN_PASSWORD') or env.get('AUTOBOTS_ADMIN_PASSWORD')
    if not password:
        raise RuntimeError('Execute PREPARAR antes ou defina AUTOBOTS_ADMIN_PASSWORD. A senha nunca e impressa pelo teste.')
    admin = login(os.environ.get('AUTOBOTS_ADMIN_USER') or env.get('AUTOBOTS_ADMIN_USER', 'admin'), password)
    suffix = uuid.uuid4().hex[:12]
    user_password = secrets.token_urlsafe(24)
    def create(resource, body):
        return request(SOURCE, '/' + resource, admin, body, expected=201)
    a = create('empresas', {'razaoSocial': 'Toyota teste ' + suffix, 'nomeFantasia': 'Unidade A'})['id']
    b = create('empresas', {'razaoSocial': 'Volkswagen teste ' + suffix})['id']
    address = create('enderecos', {'cidade': 'Sao Paulo', 'rua': 'Rua AV5', 'numero': '10', 'estado': 'SP', 'bairro': 'Centro', 'codigoPostal': '01001000'})['id']
    phone = create('telefones', {'ddd': '11', 'numero': '999990000'})['id']
    doc = create('documentos', {'tipo': 'RG', 'numero': 'TESTE-' + suffix, 'dataEmissao': '2020-01-01'})['id']
    people = {}
    credentials = {}
    for name, profile, company in [('gerente','GERENTE',a), ('gerenteB','GERENTE',b), ('vendedor','VENDEDOR',a), ('cliente','CLIENTE',a), ('clienteB','CLIENTE',b), ('fornecedor','FORNECEDOR',a)]:
        data = {'nome': name + ' ' + suffix, 'perfis': [profile], 'empresaId': company}
        if name in ('cliente','vendedor'):
            data.update(enderecoId=address, telefonesIds=[phone], documentosIds=[doc])
        people[name] = create('usuarios', data)['id']
        if profile != 'FORNECEDOR':
            credentials[name] = create('credenciais-senha', {'nomeUsuario': name + '-' + suffix, 'senha': user_password, 'usuarioId': people[name]})['id']
    create('emails', {'endereco': suffix + '@example.com', 'usuarioId': people['cliente']})
    tokens = {name: login(name + '-' + suffix, user_password) for name in credentials}
    plate = ''.join(secrets.choice(string.ascii_uppercase) for _ in range(3)) + ''.join(secrets.choice(string.digits) for _ in range(4))
    car = create('veiculos', {'tipo': 'HATCH', 'modelo': 'Corolla', 'placa': plate, 'proprietarioId': people['cliente']})['id']
    unused_car = create('veiculos', {'tipo': 'SUV', 'modelo': 'Sem atendimento', 'placa': plate[:3] + '0A' + plate[-2:], 'proprietarioId': people['cliente']})['id']
    service = create('servicos', {'nome': 'Revisao AV5', 'descricao': 'Revisao completa', 'valor': 120.5, 'empresaId': a})['id']
    merchandise = create('mercadorias', {'nome': 'Filtro AV5', 'descricao': 'Filtro de oleo', 'valor': 30.5, 'quantidade': 5, 'fabricacao': '2020-01-01', 'validade': '2040-12-31', 'empresaId': a, 'fornecedorId': people['fornecedor']})['id']
    create('mercadorias', {'nome': 'Sem estoque', 'valor': 10, 'quantidade': 0, 'fabricacao': '2020-01-01', 'validade': '2040-12-31', 'empresaId': a})
    create('servicos', {'nome': 'Outra empresa', 'valor': 1, 'empresaId': b})
    for day in ['2026-01-01', '2026-01-31', '2026-02-01']:
        create('vendas', {'identificacao': suffix + day, 'cadastro': day, 'empresaId': a, 'clienteId': people['cliente'], 'funcionarioId': people['vendedor'], 'veiculoId': car, 'servicosIds': [service], 'mercadoriasIds': [merchandise]})
    print('Dados de duas empresas criados por HTTP no AutoManager.', flush=True)
    snapshots = {}
    for name in RESOURCES:
        base = URLS[name]
        query = '?inicio=2026-01-01&fim=2026-01-31' if name == 'vendas' else ''
        path = f'/empresas/{a}/{name}' + query
        request(base, path, expected=401)
        request(base, path, admin[:-8] + 'AAAAAAAB', expected=401)
        request(base, path, tokens['cliente'], expected=403)
        request(base, path, tokens['vendedor'], expected=403)
        request(base, f'/empresas/{b}/{name}' + query, tokens['gerente'], expected=403)
        snapshot = request(base, path, tokens['gerente'])
        assert snapshot['empresa']['id'] == a
        assert snapshot['_links']['self']['href'].endswith(path)
        assert all(item.get('empresaId', a) == a for item in snapshot['_embedded'][name])
        snapshots[name] = snapshot
        print(f'{name}-api: JWT, perfil, isolamento por empresa e resposta completa aprovados.', flush=True)
    customer = snapshots['clientes']['_embedded']['clientes'][0]
    assert snapshots['clientes']['total'] == 1 and customer['id'] == people['cliente']
    assert customer['documentos'][0]['numero'] == 'TESTE-' + suffix
    assert customer['telefones'][0]['ddd'] == '11' and customer['endereco']['rua'] == 'Rua AV5'
    assert customer['emails'][0]['endereco'] == suffix + '@example.com'
    assert 'senha' not in json.dumps(snapshots).lower() and 'nomeUsuario' not in json.dumps(snapshots)
    assert snapshots['funcionarios']['total'] == 2
    assert {x['id'] for x in snapshots['funcionarios']['_embedded']['funcionarios']} == {people['gerente'], people['vendedor']}
    assert snapshots['catalogo']['total'] == 2
    assert {x['tipo'] for x in snapshots['catalogo']['_embedded']['catalogo']} == {'SERVICO','MERCADORIA'}
    assert all(x['cadastro'] for x in snapshots['catalogo']['_embedded']['catalogo'])
    assert snapshots['vendas']['total'] == 2
    assert snapshots['vendas']['_embedded']['vendas'][0]['servicos'][0]['id'] == service
    assert snapshots['vendas']['_embedded']['vendas'][0]['mercadorias'][0]['id'] == merchandise
    assert snapshots['veiculos']['total'] == 1 and snapshots['veiculos']['_embedded']['veiculos'][0]['id'] == car
    assert len(snapshots['veiculos']['_embedded']['veiculos'][0]['atendimentos']) == 3
    paged = request(URLS['catalogo'], f'/empresas/{a}/catalogo?pagina=0&tamanho=1', admin)
    next_url = paged['_links']['next']['href']
    # O host do link e o proprio servidor consultado; a segunda pagina e percorrida de verdade.
    parsed = urllib.parse.urlsplit(next_url)
    next_page = request(URLS['catalogo'], parsed.path + '?' + parsed.query, admin)
    assert next_page['_embedded']['catalogo'][0]['tipo'] == 'MERCADORIA'
    request(URLS['vendas'], f'/empresas/{a}/vendas?inicio=2026-02-01&fim=2026-01-01', admin, expected=400)
    request(URLS['clientes'], f'/empresas/{a}/clientes?empresaId={b}', admin, expected=400)
    request(URLS['clientes'], '/empresas/999999999/clientes', admin, expected=404)
    request(SOURCE, f'/usuarios/{people["cliente"]}', admin, {'nome': 'Atualizado em tempo real'}, method='PATCH')
    updated = request(URLS['clientes'], f'/empresas/{a}/clientes', admin)
    assert updated['_embedded']['clientes'][0]['nome'] == 'Atualizado em tempo real'
    request(SOURCE, f'/credenciais-senha/{credentials["gerente"]}', admin, {'inativo': True}, method='PATCH')
    for name in RESOURCES:
        request(URLS[name], f'/empresas/{a}/{name}', tokens['gerente'], expected=401)
    print(f'AV5 JAVA: INTEGRACAO APROVADA. {checks} respostas HTTP verificadas; paginacao, periodo inclusivo, atualizacao e revogacao nos cinco servicos.', flush=True)

if __name__ == '__main__':
    try:
        main()
    except Exception as error:
        print(f'Falha na verificacao: {error}', file=sys.stderr)
        sys.exit(1)

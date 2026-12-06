"""Interrompe somente servicos desta stack, sem excluir volumes ou dados."""
import json
import subprocess
import time
import importlib.util
from pathlib import Path
spec = importlib.util.spec_from_file_location('verificacao_av5', Path(__file__).with_name('verificar-integracao.py'))
test = importlib.util.module_from_spec(spec)
spec.loader.exec_module(test)

def docker(*args):
    subprocess.run(['docker','compose',*args],cwd=test.ROOT,check=True)

def wait(fn):
    for _ in range(90):
        try:
            if fn():
                return
        except Exception:
            pass
        time.sleep(1)
    raise RuntimeError('Tempo excedido aguardando recuperacao dos servicos.')

def main():
    password=test.os.environ.get('AUTOBOTS_ADMIN_PASSWORD') or test.env.get('AUTOBOTS_ADMIN_PASSWORD')
    token=test.login(test.env.get('AUTOBOTS_ADMIN_USER','admin'),password)
    company=test.request(test.SOURCE,'/empresas',token,{'razaoSocial':'Persistencia AV5 '+test.uuid.uuid4().hex},expected=201)['id']
    customer=test.request(test.SOURCE,'/usuarios',token,{'nome':'Persistencia confirmada','perfis':['CLIENTE'],'empresaId':company},expected=201)['id']
    route=f'/empresas/{company}/clientes'
    assert test.request(test.URLS['clientes'],route,token)['_embedded']['clientes'][0]['id']==customer
    stopped=False
    try:
        docker('stop','automanager');stopped=True
        for name,base in test.URLS.items():
            path=f'/empresas/{company}/{name}'+('?inicio=2026-01-01&fim=2026-12-31' if name=='vendas' else '')
            test.request(base,path,token,expected=503)
        print('Origem parada: as cinco APIs retornaram 503, sem liberar dados nem tratar falha como lista vazia.',flush=True)
        docker('start','automanager');stopped=False
        wait(lambda:test.request(test.SOURCE,'/health')['status']=='ok')
        for name,base in test.URLS.items():
            path=f'/empresas/{company}/{name}'+('?inicio=2026-01-01&fim=2026-12-31' if name=='vendas' else '')
            wait(lambda:test.request(base,path,token)['empresa']['id']==company)
        result=test.request(test.URLS['clientes'],route,token)
        assert result['_embedded']['clientes'][0]['nome']=='Persistencia confirmada'
        docker('restart','clientes-api')
        wait(lambda:test.request(test.URLS['clientes'],route,token)['_embedded']['clientes'][0]['id']==customer)
        print('AV5 JAVA: RECUPERACAO APROVADA. Dados H2 e JWT preservados; APIs voltaram a consultar e clientes-api reiniciou independentemente.',flush=True)
    finally:
        if stopped:
            docker('start','automanager')

if __name__=='__main__':
    main()

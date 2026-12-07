# Instalação de testes com Tomcat e Maia Edge

O Tomcat do servidor atende na porta 8082 em `/opt/tomcat`. O REST fiscal roda em um serviço separado na porta 3435 e escuta em `127.0.0.1`. O Nginx do VPS termina o HTTPS e encaminha apenas `/nfeemissor/` ao Tomcat pelo WireGuard. O endereço `10.77.0.2` no arquivo do Nginx segue o exemplo do Maia Edge. Confirme o IP do servidor antes de ativar o site.

Os modelos usam **SEFAZ homologação** e **Mercado Pago Teste**, ainda que a aplicação rode no servidor de produção. Use Java 21 no servidor, além de `python3-fonttools` e `fonts-dejavu-core` para o alias de fonte usado pelo DANFE.

## Compilar no checkout

Na raiz do repositório, rode:

```bash
mvn -f nfeemissor/pom.xml clean package
mvn -f nfe-emissor-web/pom.xml clean package
```

Leve ao servidor os arquivos de `deploy/`, os dois artefatos recém-gerados e o diretório `nfeemissor/schemas/schemas/`. O nome do WAR instalado é `nfeemissor.war`.

## Instalar o serviço fiscal no servidor Tomcat

Na raiz do checkout, ou ajustando os caminhos aos arquivos copiados:

```bash
sudo deploy/install-emissor.sh \
  nfeemissor/target/nfeemissor-1.0-SNAPSHOT-jar-with-dependencies.jar \
  nfeemissor/schemas/schemas
sudo install -o root -g tomcat -m 0640 /caminho/do/certificado.pfx \
  /opt/nfeemissor/certificados/emitente.pfx
sudoedit /opt/nfeemissor/NFeEmissor.json
sudo systemctl enable --now nfeemissor
sudo systemctl status nfeemissor
sudo ss -ltnp 'sport = :3435'
```

Preencha a senha do PFX no JSON e confirme a UF e o ambiente. O serviço executa como `tomcat:tomcat` e usa `/opt/nfeemissor/home`, inclusive para a fonte do DANFE. O JAR, o certificado e a configuração ficam sob propriedade de `root`, com leitura para o grupo `tomcat`. Os diretórios `home` e `xml` pertencem a `tomcat:tomcat`. Em uma atualização, o instalador preserva o JSON. Reinicie o serviço depois de instalar o novo JAR.

## Preparar o banco e instalar o WAR

Use um banco preparado para a loja e uma conta MySQL dedicada ao esquema, com as permissões de DDL necessárias se o Hibernate for atualizar as tabelas. O script `database/nfe_mysql.sql` remove tabelas e inclui dados de demonstração. Para uma instalação nova, revise o script antes de aplicá-lo a um banco vazio. Para um banco existente, faça backup e aplique as migrações necessárias. Troque as credenciais administrativas de demonstração antes de liberar o endereço externo. O instalador mantém o banco existente.

```bash
sudo deploy/install-web.sh nfe-emissor-web/target/nfeemissor.war
sudoedit /etc/nfeemissor/web.env
sudo deploy/install-web.sh nfe-emissor-web/target/nfeemissor.war
```

Na primeira execução sem o arquivo de ambiente, o instalador cria o modelo e deixa o Tomcat em execução. Depois de preencher o arquivo, a segunda execução instala o WAR com dono `tomcat:tomcat`, reinicia o Tomcat e verifica o login em HTTP. O reinício afeta os outros aplicativos desse Tomcat. O backup do WAR e do diretório anterior fica em `/opt/tomcat/nfe-backups/`.

Em **Configurações → Sistema**, confirme a porta do emissor `3435`, o caminho de XML `/opt/nfeemissor/xml`, o ambiente de homologação e a série/numeração do teste. Selecione **Loja virtual** como página inicial se quiser abrir a vitrine na raiz. Confira o login e a leitura do catálogo antes de ativar o acesso externo.

## Mercado Pago

O arquivo `/etc/nfeemissor/web.env` é lido pelo systemd ao iniciar o Tomcat. Preencha `NFE_MP_ACCESS_TOKEN` com o Access Token da aplicação no ambiente **Teste**, mantenha `NFE_MP_AMBIENTE=TESTE` e use `NFE_MP_RETURN_URL=https://store.maiaplatform.org/nfeemissor/loja/pedidos.xhtml`. Reinicie o Tomcat após alterar o arquivo. Em **Sistema**, configure também o CNPJ da credenciadora se testar emissão com cartão.

O checkout hospedado devolve o navegador à página **Minhas compras**. A confirmação é feita quando o cliente ou a equipe consulta o pagamento. O Tomcat precisa conseguir sair para `https://api.mercadopago.com`. Essa versão opera por consulta à API, sem um webhook público. A senha do Nginx protege o retorno no navegador e pode precisar ser digitada novamente em uma nova sessão. Use a autenticação da loja normalmente após a barreira do Nginx.

## Ativar o domínio no VPS do Maia Edge

Confirme que o DNS de `store.maiaplatform.org` aponta para o VPS. No VPS, confirme o acesso pelo túnel com `curl -I http://10.77.0.2:8082/nfeemissor/login.xhtml`. Restrinja o alcance direto da porta 8082 no servidor de origem conforme as regras do Maia Edge. O VPS precisa dessa porta pelo WireGuard. No VPS, publique as portas 80 e 443.

Use um único arquivo ativo para o host no Nginx. Se o Maia Edge já gerencia esse domínio, ajuste a entrada existente para evitar dois blocos concorrentes. Em uma instalação Debian/Ubuntu com `sites-available` e `sites-enabled`, partindo de uma configuração sem esse host:

```bash
sudo install -m 0644 deploy/store-acme.conf /etc/nginx/sites-available/store.maiaplatform.org
sudo ln -s /etc/nginx/sites-available/store.maiaplatform.org /etc/nginx/sites-enabled/store.maiaplatform.org
sudo nginx -t
sudo systemctl reload nginx
sudo certbot certonly --webroot -w /var/www/html -d store.maiaplatform.org
sudo htpasswd -cB /etc/nginx/store.htpasswd roberto
sudo chown root:www-data /etc/nginx/store.htpasswd
sudo chmod 0640 /etc/nginx/store.htpasswd
sudo install -m 0644 deploy/store.maiaplatform.org.conf /etc/nginx/sites-available/store.maiaplatform.org
sudo nginx -t
sudo systemctl reload nginx
```

O comando `htpasswd` é fornecido pelo pacote `apache2-utils`. Use `-B` sem `-c` se o arquivo de senhas já existir. O arquivo TLS aponta para os caminhos usuais do Certbot. Ajuste-os se a emissão criar outro nome de linhagem.

Verifique que `curl -I https://store.maiaplatform.org/nfeemissor/login.xhtml` retorna 401 sem autenticação. Depois, abra o domínio no navegador fora da rede local, entre com as duas credenciais e confira vitrine, dashboard e checkout de teste. Confirme que `/manager/` no domínio retorna 404. Use o [roteiro de homologação](../docs/ROTEIRO_HOMOLOGACAO_LOJA_VIRTUAL.md) para validar o fluxo fiscal sem emitir notas de produção.

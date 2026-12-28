# Live On Clan

Plugin oficial do **Live On** para RuneLite. Reúne comunicados do clã, solicitações de rank, rankings mensais, membros ao vivo e integração opcional com o Discord.

> Desenvolvido exclusivamente para membros do clan Live On. Os recursos online são liberados após a verificação do personagem no grupo do clã.

## Como começar

1. Instale **Live On Clan** pelo Plugin Hub.
2. Abra as configurações e ative **Conectar ao clan**, opção necessária para utilizar os recursos online.
3. Ative também as funções opcionais que deseja usar: **Mostrar lives online**, **Participar do ranking MVP**, **Participar do ranking de PBs** e **Enviar drops ao Discord**.
4. Entre no Clan Chat do Live On, abra o painel e clique em **Verificar agora**.

## Comunicados

Receba avisos publicados pela staff e consulte o comunicado fixado ao entrar no jogo.

## Ranks

- Identifica o rank atual exibido no Clan Chat.
- Verifica Quest Points, Combat Achievements, total level e itens importantes.
- Mostra o melhor rank disponível e os requisitos do próximo objetivo.
- Permite solicitar a promoção diretamente pelo plugin.
- Avisa quando todos os requisitos para um novo rank forem alcançados.

![Notificação de promoção de rank no RuneLite](assets/readme/rank-promotion-notification.png)

## Rankings MVP

- **MVP Drops:** maiores valores obtidos em drops válidos durante o mês.
- **MVP EHB:** progresso mensal de Efficient Hours Bossed pelo Wise Old Man.
- **MVP EHP:** progresso mensal de Efficient Hours Played pelo Wise Old Man.

- **Logs:** itens novos no Collection Log durante o mês, pelo Wise Old Man.
- **Pets:** pets conseguidos durante o mês.

Os rankings exibem até 25 jogadores e reiniciam no início de cada mês. Quem lidera um MVP ganha a tag **MVP** na lista e no chat do clã, com uma cor para cada ranking: dourada para Drops, vermelha para EHB e verde-água para EHP. Logs e Pets dão as tags **LOG** e **PET**.

## Rankings de PBs

Consulte os melhores tempos dos membros verificados do Live On. A participação é opcional: somente com **Participar do ranking de PBs** ativado o plugin lê os PBs visíveis do personagem local no Adventure Log, nos Combat Achievements e nos scoreboards compatíveis, enviando-os ao ranking privado do clã.

## Live ON

Veja quais membros vinculados estão ao vivo na Twitch, abra a transmissão pelo painel e encontre a identificação **LIVE** no chat e na lista do clã.

## Agenda de eventos

Os próximos eventos do clã aparecem no painel com contagem regressiva. Clique em **Me avisar** para receber um aviso do RuneLite 15 minutos antes.

## Resumo da sessão

Enquanto você joga e depois de sair, o painel mostra tempo jogado, XP, EHB, valor dos drops, kills, itens novos do Collection Log e destaques. O EHB é calculado com as taxas do Wise Old Man. Clique em **-** para ver só os totais. O resumo fica só no seu computador e pode ser desligado nas configurações.

## Drops e pets no Discord

Opcionalmente, o plugin publica drops elegíveis e pets no Discord do clã com captura do jogo e informações do drop. Filtros de valor, item e origem reduzem publicações desnecessárias; drops de PvP e mundos temporários são desconsiderados.

## Vínculo com o Discord

Opcionalmente, clique em **Linkar ao Discord** no rodapé do painel e confirme o código em liveon.gg, com o Discord que é dono do personagem. A partir daí, só os computadores linkados enviam drops e PBs ou usam a área da staff com o seu nome. Em um computador novo, basta linkar de novo; para desfazer, use a mesma página do site.

## Privacidade

O plugin utiliza serviços externos do Live On e consulta o grupo `1945` do Wise Old Man para verificar o personagem. As integrações são opcionais e ficam desativadas por padrão. Ao ativá-las, o endereço IP e o nome do personagem são enviados aos serviços necessários. A publicação no Discord também envia os dados do drop e uma captura do jogo. Ao linkar, o plugin guarda uma chave aleatória nas configurações do RuneLite e a envia somente ao servidor do clã. O plugin não coleta credenciais da conta.

Distribuído sob a licença BSD 2-Clause.

# Colony Dynasty (1.21.1)

MineColonies 정착지에서 대를 이어 더 뛰어난 아이를 낳고 더 강한 제국을 만드는 마인크래프트 모드입니다. 크루세이더 킹즈에서 영감을 받았습니다. 시민과 친해지고, 결혼하고, 가문을 잇습니다. 시민의 외형은 MCA Reborn에서 가져옵니다.

*A dynasty mod for MineColonies, inspired by Crusader Kings. Befriend and marry citizens, raise gifted heirs, and pass your colony down the generations. Citizens wear MCA Reborn looks.*

아직 개발 중인 0.2.0 버전입니다. 긴 플레이의 밸런스는 충분히 시험하지 않았습니다.

| 대화 | 가계도 |
| --- | --- |
| ![대화 화면](images/talk.jpg) | ![가계도 화면](images/tree.jpg) |

![MCA 외형을 한 시민들](images/citizens.jpg)

## 버전

| 브랜치 | 마인크래프트 | 로더 |
| --- | --- | --- |
| [`1.20.1`](https://github.com/neighborsbear/ColonyDynasty/tree/1.20.1) | 1.20.1 | Forge |
| [`1.21.1`](https://github.com/neighborsbear/ColonyDynasty/tree/1.21.1) | 1.21.1 | NeoForge |

두 버전의 기능은 같습니다.

## 필요한 것

버전마다 필요한 모드의 버전이 다릅니다. 쓰는 마인크래프트 버전의 표를 보세요. 서버와 접속하는 사람 모두 설치해야 합니다.

### Minecraft 1.20.1 (Forge)

| 필요한 것 | 버전 | 테스트한 버전 |
| --- | --- | --- |
| Java | 17 | |
| Forge | 47.1.0 이상 | 47.4.28 |
| [MineColonies](https://github.com/ldtteam/minecolonies) | 1.20.1-1.1.1332 이상 | 1.20.1-1.1.1332 |
| [MCA Reborn](https://modrinth.com/mod/minecraft-comes-alive-reborn) | 7.7.7 이상 | 7.7.7+1.20.1 |
| Structurize | 1.20.1-1.0.825-snapshot 이상 | 1.20.1-1.0.826 |
| BlockUI | 1.20.1-1.0.190-snapshot 이상 | 1.20.1-1.0.194 |
| Domum Ornamentum | 1.20.1-1.0.288-snapshot 이상 | 1.20.1-1.0.296 |

모드 파일: `colonydynasty-0.2.0-forge-1.20.1.jar`

### Minecraft 1.21.1 (NeoForge)

| 필요한 것 | 버전 | 테스트한 버전 |
| --- | --- | --- |
| Java | 21 | |
| NeoForge | 21.1.200 이상 | 21.1.268 |
| [MineColonies](https://github.com/ldtteam/minecolonies) | 1.1.1457-1.21.1-snapshot 이상 | 1.1.1457-1.21.1-snapshot |
| [MCA Reborn](https://modrinth.com/mod/minecraft-comes-alive-reborn) | 7.8.6 이상 | 7.8.6+1.21.1 |
| Structurize | 1.0.837-1.21.1-snapshot 이상 | 1.0.840-1.21.1 |
| BlockUI | 1.0.199-1.21.1-snapshot 이상 | 1.0.212-1.21.1-snapshot |
| Domum Ornamentum | 1.0.223-snapshot 이상 | 1.0.237-snapshot |

모드 파일: `colonydynasty-0.2.0-neoforge-1.21.1.jar`

Structurize, BlockUI, Domum Ornamentum은 MineColonies가 요구하는 모드입니다.

## 시작하기

1. MineColonies 정착지를 만들면 왕조 창건 화면이 나옵니다. 가문 이름과 플레이 방식을 고릅니다.
2. 시민을 우클릭하고 시민 창 왼쪽 맨 위의 하트 탭을 누르면 대화 화면이 열립니다. 퀘스트나 불만이 있는 시민은 그 창이 먼저 나오고, 닫으면 시민 창이 나옵니다.
3. 대화하고 선물해서 호감도를 올린 뒤 청혼하고 아이를 얻습니다.

## 기능

### 혈통

- 사람마다 무력, 기예, 학식, 기지의 네 재능이 있고 아이는 부모의 재능과 특성을 물려받습니다.
- 재능이 높은 시민은 더 높은 능력치로 태어나고 더 빨리 배웁니다.
- 가까운 친척끼리 아이를 낳으면 재능이 깎이고 결함이 생길 수 있습니다.
- 아이의 외모는 두 부모를 섞은 모습입니다.

### 시민과의 상호작용

| 행동 | 조건 |
| --- | --- |
| 대화, 농담, 이야기, 칭찬 | 포옹, 구애, 입맞춤까지 합쳐 하루 6번 |
| 선물 | 하루 한 번. 손에 든 물건을 줍니다 |
| 따라오기, 기다리기 | 호감도 10 또는 정착지 관리 권한 |
| 포옹 | 호감도 15 |
| 구애 | 호감도 20. 친척이 아닌 성인만 |
| 청혼 | 호감도 60. 친척이 아닌 성인만 |
| 아이 갖기 | 배우자, 호감도 40, 정착지에 빈자리 |

시민마다 성격과 선물 취향이 있어 좋아하는 행동이 다릅니다.

### 플레이어의 삶

- **죽지 않는 시조** (기본): 늙지 않고 자손이 왕좌를 잇습니다.
- **수명이 있는 통치자**: 직접 다스리다 늙어 죽으면 후계자가 되어 이어서 플레이합니다. 수명은 평균 400일이고 사람마다 20% 안팎으로 다릅니다.
- 어느 방식이든 살아 있는 동안 성인이 된 자손으로 옮겨 갈 수 있습니다. 되돌릴 수 없습니다.

### 왕조

- 출생, 성인식, 건설로 위신을 얻고 남작령에서 백작령, 공작령, 왕국, 제국으로 오릅니다. 작위가 오르면 정착지 전체의 성장이 빨라집니다.
- 계승법은 장자, 말자, 능력 가운데 고르고 후계자를 직접 지명할 수도 있습니다.
- 가계도에서 사람을 누르면 그 사람이 중심이 됩니다. 휠을 올리면 시조까지 볼 수 있습니다.

### 궁정 사건

- 병, 후원 요청, 상속 다툼, 불륜이 평균 3일마다 하나씩 일어납니다. 정착지를 관리하는 플레이어가 답을 고릅니다.
- 채팅 알림을 누르거나 `/dynasty court`를 치면 창이 열립니다. 2일 안에 답하지 않으면 나서지 않은 것으로 끝납니다.
- 답에 따라 위신, 호감도, 능력치, 나이, 후계자, 혼인이 바뀝니다. 관리자가 여럿이면 먼저 고른 답이 적용됩니다.

## 아이템

모두 순서 없는 조합법입니다.

| 아이템 | 쓰는 법 | 재료 |
| --- | --- | --- |
| 왕조 헌장 | 허공에 우클릭: 왕조 창건. 성인 시민에게 우클릭: 그 시민이 시조가 됨 | 종이, 깃털, 먹물 주머니, 금 주괴, 빨간색 염료 |
| 혼인 계약서 | 시민 둘에게 차례로 우클릭: 혼인 | 종이, 깃털, 먹물 주머니, 양귀비 |
| 왕조 연대기 | 허공에 우클릭: 가계도. 시민에게 우클릭: 혈통 확인 | 책, 깃털, 먹물 주머니, 금 조각 |

## 명령어

| 명령어 | 하는 일 |
| --- | --- |
| `/dynasty` | 왕조의 상태 |
| `/dynasty members` | 가문 사람 목록 |
| `/dynasty inspect <시민 id>` | 시민의 혈통 |
| `/dynasty heir <시민 id>`, `/dynasty heir clear` | 후계자 지명과 취소 |
| `/dynasty law <계승법>` | 계승법 바꾸기 |
| `/dynasty name <이름>` | 가문 이름 바꾸기 |
| `/dynasty court` | 답을 기다리는 궁정 사건 열기 |
| `/dynasty court start <사건>` | 궁정 사건 일으키기 (OP) |
| `/dynasty prestige <값>` | 위신 정하기 (OP) |

## MCA 주민

MCA는 시민의 외형만 맡습니다. 자연 마을에는 바닐라 주민이 그대로 살고, MCA의 마을 기능(여관 방문객, 현상금 사냥꾼, 사신)은 멈춥니다. MCA 원래대로 쓰려면 설정에서 "야생의 MCA 주민"을 켜세요. 이미 MCA 주민으로 바뀐 주민은 되돌아오지 않습니다.

## 설정

모드 목록의 설정 화면에서 플레이 방식, 평균 수명, 수명의 개인차, 야생의 MCA 주민을 바꿀 수 있습니다. 나머지 수치는 `config/colonydynasty-common.toml`에 있습니다.

## 빌드

Java 21로 Gradle을 실행합니다.

```
./gradlew build
```

jar는 `build/libs`에 만들어집니다.

## 라이선스

[GPL-3.0](LICENSE). MineColonies와 MCA Reborn은 각 제작자의 모드이며 이 저장소에 들어 있지 않습니다. 이 모드는 두 모드의 공식 모드가 아닙니다.

"""Build the quiz bank from a local copy of the pinned 1961 KRV JSON."""
import argparse
from collections import Counter, defaultdict
import hashlib
import json
from pathlib import Path
import random
import re
import unicodedata

SOURCE_SHA = '5b76e6372773aca94806042de7874d2ae9e1f45b581bf5d0f2b3d0fb12e93d49'
TARGET = 1000
DESTINATION = Path(__file__).resolve().parents[1] / 'src/main/resources/quiz/bible'
GROUPS = [
    '아브라함 아브람 이삭 야곱 에서 요셉 베냐민 유다 르우벤 시므온 레위 라헬 레아 리브가 사라 하갈 이스마엘 라반',
    '모세 아론 미리암 여호수아 갈렙 발람 발락 고라 엘르아살 비느하스',
    '사울 다윗 솔로몬 요나단 압살롬 요압 아브넬 나단 사무엘 엘리야 엘리사 기드온 삼손 룻 나오미 보아스',
    '여로보암 르호보암 아합 이세벨 여호사밧 히스기야 요시야 느부갓네살 다니엘 에스더 모르드개 느헤미야 에스라 이사야 예레미야 에스겔',
    '예수 베드로 안드레 야고보 요한 빌립 도마 마태 바울 바나바 실라 디모데 디도 스데반 아볼로 마르다 마리아 나사로',
    '예루살렘 베들레헴 나사렛 가버나움 사마리아 여리고 벧엘 헤브론 세겜 가나 다메섹 길갈 미스바',
    '이스라엘 애굽 가나안 바벨론 앗수르 아람 모압 에돔 암몬 블레셋 갈릴리 유대 수리아 로마 에베소 고린도',
    '양 염소 소 송아지 수소 암소 숫양 비둘기 나귀 사자 늑대 뱀 독수리 말벌',
    '떡 포도주 물 기름 꿀 보리 밀 소금 포도 무화과 석류 향품 유향 몰약 만나',
    '하늘 땅 바다 강 산 광야 들 성읍 집 성전 회막 성막 궁전 동산 골짜기 우물',
    '칼 창 활 방패 지팡이 나팔 제단 언약궤 등잔 향로 수건 옷 왕관 금 은 놋 철 돌 나무',
    '믿음 소망 사랑 지혜 지식 은혜 죄 생명 평안 기쁨 영광 진리 말씀 능력 권세 율법 계명 복음',
    '아버지 어머니 아들 딸 형제 자매 남편 아내 종 왕 제사장 선지자 사도 제자 백성 장로',
]
# Only include spelling changes and close equivalents that preserve the answer.
ALIASES = {
    '애굽': ['이집트'], '바벨론': ['바빌론'], '다메섹': ['다마스쿠스'],
    '수리아': ['시리아'], '앗수르': ['아시리아'], '가버나움': ['가파르나움'],
    '언약궤': ['계약궤', '언약의 궤'], '선지자': ['예언자'],
    '나귀': ['당나귀'], '놋': ['청동'], '떡': ['빵'], '포도주': ['포도 술'],
    '예수': ['예수님'], '모세': ['모세 선지자'], '바울': ['사도 바울', '바울 사도'],
    '왕관': ['면류관'], '성읍': ['고을'], '암소': ['암컷 소'], '수소': ['수컷 소'],
    '숫양': ['수양', '수컷 양'], '형제': ['남자 형제'],
}
PARTICLES = '에게서는|에게서|에서는|에게로|으로부터|로부터|까지는|에게는|께서는|으로는|으로써|으로서|에서는|이라도|이나|라도|으로|에게|에서|까지|부터|께서|이라|처럼|같이|보다|한테|와|과|은|는|이|가|을|를|의|도|에|로|께|나|만'
WORDS = {word: group.split() for group in GROUPS for word in group.split()}
WORD_PATTERN = re.compile(r'(?<![가-힣])(' + '|'.join(sorted(WORDS, key=lambda word: (-len(word), word))) + r')(' + PARTICLES + r')?(?![가-힣])')
VALID_LINE = re.compile(r'[가-힣 ,.!?;:·\-]+')
FORMATS = {'easy': ('OX', 50, 1), 'medium': ('MULTIPLE_CHOICE', 100, 1), 'hard': ('WRITTEN', 200, 2)}

def normalize(value):
    return ''.join(char for char in unicodedata.normalize('NFKC', value).casefold() if char.isalnum())

def matches_written_part(value, part):
    """Match one labeled answer, tolerating harmless response formatting."""
    normalized = normalize(value)
    for answer in part['accepted']:
        accepted = normalize(answer)
        if normalized in (accepted, accepted + '입니다', accepted + '이에요', accepted + '예요'):
            return True
    return False

def grams(text):
    words = text.split()
    return set(zip(words, words[1:], words[2:], words[3:]))

def replace_words(text, replacements):
    for match, replacement in reversed(replacements):
        start, end = match.span(1)
        text = text[:start] + replacement + text[end:]
    return text

def distractors(match, text, rng):
    word = match.group(1)
    contextual = {other.group(1) for other in WORD_PATTERN.finditer(text)}
    candidates = sorted(set(WORDS[word]) - contextual)
    # Keep particles grammatical when swapping words in the middle of a verse.
    if match.group(2) in {'이', '가', '은', '는', '을', '를', '과', '와', '로', '으로', '이라'}:
        ending = (ord(word[-1]) - ord('가')) % 28
        candidates = [
            candidate for candidate in candidates
            if ((ord(candidate[-1]) - ord('가')) % 28 == 0) == (ending == 0)
        ]
    equivalents = {normalize(alias) for alias in ALIASES.get(word, [])}
    candidates = [candidate for candidate in candidates if normalize(candidate) not in equivalents]
    rng.shuffle(candidates)
    return candidates

def answer_key(match):
    word = match.group(1)
    accepted = [word, *ALIASES.get(word, [])]
    particle = match.group(2)
    if particle:
        accepted.extend(value + particle for value in list(accepted))
    return {'example': word, 'accepted': accepted}

def build_row(level, book, chapter, verse, text, matches, rng, ox_correct):
    kind, points, count = FORMATS[level]
    pool = [(match, distractors(match, text, rng)) for match in matches
            if sum(found.group(1) == match.group(1) for found in matches) == 1]
    rng.shuffle(pool)
    row = dict(id=f'bible-krv-{book:02}-{chapter:03}-{verse:03}',
               difficulty=level.upper(), format=kind, points=points,
               source=dict(bookNumber=book, chapter=chapter, verse=verse, text=text))
    if level == 'hard':
        picks = sorted([entry[0] for entry in pool[:count]], key=lambda match: match.start())
        if len(picks) < count or picks[1].start() - picks[0].end() < 5:
            return None
        row['prompt'] = '문맥에 맞게 ①과 ②에 들어갈 말을 각각 적어 보세요.'
        row['excerpt'] = replace_words(text, list(zip(picks, ('[①]', '[②]'))))
        row['answer'] = {'parts': [answer_key(pick) for pick in picks]}
    else:
        required_options = 3 if level == 'medium' else int(not ox_correct)
        ready = [(match, options) for match, options in pool if len(options) >= required_options]
        if not ready:
            return None
        match, options = ready[0]
        word = match.group(1)
        if level == 'medium':
            choices = [word, *options[:3]]
            rng.shuffle(choices)
            row.update(prompt='빈칸에 들어갈 말을 고르세요.', excerpt=replace_words(text, [(match, '[빈칸]')]),
                       choices=choices, answer={'optionIndex': choices.index(word)})
        else:
            row.update(prompt='강조된 단어가 성경 본문과 같으면 O, 다르면 X를 고르세요.',
                       excerpt=replace_words(text, [(match, '【' + (word if ox_correct else options[0]) + '】')]),
                       answer={'correct': ox_correct, 'word': word})
    row['explanation'] = explain_answer(row)
    return row

def explain_answer(row):
    answer = row['answer']
    if row['format'] == 'OX':
        highlighted = row['excerpt'].split('【', 1)[1].split('】', 1)[0]
        word = answer['word']
        if answer['correct']:
            return f'O. 강조된 단어 ‘{highlighted}’는 본문에 쓰인 단어와 같습니다.'
        return f'X. 문제에는 ‘{highlighted}’가 들어갔지만, 본문에는 ‘{word}’가 쓰였습니다.'
    if row['format'] == 'MULTIPLE_CHOICE':
        choice = row['choices'][answer['optionIndex']]
        return f'본문의 빈칸에 들어가는 말은 ‘{choice}’입니다. 아래 구절에서 그 말이 쓰인 문맥을 확인해 보세요.'
    first, second = answer['parts']
    return (f'본문에서 ①은 ‘{first["example"]}’, ②는 ‘{second["example"]}’입니다. '
            '아래 구절에서 두 말이 쓰인 위치와 문맥을 확인해 보세요.')

def generate(books):
    rng = random.Random(328)
    used_refs, used_text = set(), set()
    fingerprints = defaultdict(list)
    verses_by_book = []
    for book in books:
        verses = []
        for chapter, chapter_verses in enumerate(book['chapters'], 1):
            for verse, text in enumerate(chapter_verses, 1):
                if VALID_LINE.fullmatch(text) and 21 <= len(text) <= 150:
                    matches = list(WORD_PATTERN.finditer(text))
                    if matches:
                        verses.append((chapter, verse, text, matches))
        rng.shuffle(verses)
        verses_by_book.append(verses)

    banks = {}
    for level in ('hard', 'medium', 'easy'):
        rows = []
        expiry = [iter(verses) for verses in verses_by_book]
        book_order = list(range(len(books)))
        while len(rows) < TARGET:
            previous_count = len(rows)
            rng.shuffle(book_order)
            for index in book_order:
                for chapter, verse, text, matches in expiry[index]:
                    canonical = normalize(text)
                    ref = (index, chapter, verse)
                    if ref in used_refs or canonical in used_text:
                        continue
                    shingles = grams(text)
                    if shingles and any(len(shingles & seen) / min(len(shingles), len(seen)) >= .76
                                        for gram in shingles for seen in fingerprints[gram]):
                        continue
                    row = build_row(level, index + 1, chapter, verse, text, matches, rng, len(rows) % 2 == 0)
                    if row is None:
                        continue
                    rows.append(row)
                    used_refs.add(ref)
                    used_text.add(canonical)
                    for gram in shingles:
                        fingerprints[gram].append(shingles)
                    break
                if len(rows) == TARGET:
                    break
            if len(rows) == previous_count:
                raise ValueError(f'Only {len(rows)} questions could be built for {level}')
        for row in rows:
            row['source']['book'] = books[row['source']['bookNumber'] - 1]['name']
        banks[level] = sorted(rows, key=lambda row: row['id'])
    return banks

def verify(banks, books):
    ids = set()
    for level, rows in banks.items():
        assert len(rows) == TARGET
        if level == 'easy':
            assert Counter(row['answer']['correct'] for row in rows) == {True: 500, False: 500}
        for row in rows:
            assert row['id'] not in ids
            ids.add(row['id'])
            source = row['source']
            assert source['text'] == books[source['bookNumber'] - 1]['chapters'][source['chapter'] - 1][source['verse'] - 1]
            excerpt, answer = row['excerpt'], row['answer']
            explanation = row['explanation']
            assert explanation.strip()
            if level == 'easy':
                assert (source['text'] == excerpt.replace('【', '').replace('】', '')) == answer['correct']
                assert excerpt.count('【') == excerpt.count('】') == 1
                assert explanation.startswith('O.' if answer['correct'] else 'X.')
                assert f'‘{answer["word"]}’' in explanation
                if not answer['correct']:
                    assert f'‘{excerpt.split("【", 1)[1].split("】", 1)[0]}’' in explanation
            elif level == 'medium':
                assert f'‘{row["choices"][answer["optionIndex"]]}’' in explanation
                assert len(set(row['choices'])) == 4 and excerpt.count('[빈칸]') == 1
                assert source['text'] == excerpt.replace('[빈칸]', row['choices'][answer['optionIndex']])
            else:
                assert len(answer['parts']) == 2
                for label, part in zip(('①', '②'), answer['parts']):
                    assert f'{label}은 ‘{part["example"]}’' in explanation or f'{label}는 ‘{part["example"]}’' in explanation
                for marker, part in zip(('[①]', '[②]'), answer['parts']):
                    assert excerpt.count(marker) == 1
                    for accepted in part['accepted']:
                        assert matches_written_part(accepted, part)
                        assert matches_written_part(' '.join(accepted) + ' 입니다.', part)
                    assert not matches_written_part(part['example'] + '이 아닙니다', part)
                    assert not matches_written_part('모르겠습니다', part)
                    excerpt = excerpt.replace(marker, part['example'])
                assert source['text'] == excerpt

def apply_baptist_wording(banks):
    for rows in banks.values():
        for row in rows:
            if '세례' not in row['source']['text']:
                continue
            row['excerpt'] = row['excerpt'].replace('세례', '침례')
            row['explanation'] += ' 개역한글 원문에 나오는 ‘세례’는 이 퀴즈에서 침례교 용어인 ‘침례’로 표기합니다.'
            if row['id'] == 'bible-krv-60-003-021':
                row['explanation'] += (' 이 구절은 육체를 씻는 행위와 하나님을 향하는 선한 양심을 구별합니다. '
                                       '침례교회는 침례를 구원의 조건이 아니라 신앙고백에 따른 의식으로 이해합니다.')
            assert '세례' not in row['excerpt']


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    source = args.source.read_bytes()
    if hashlib.sha256(source).hexdigest() != SOURCE_SHA:
        parser.error('Source does not match the pinned KRV JSON')
    books = json.loads(source.decode('utf-8-sig'))
    banks = generate(books)
    verify(banks, books)
    apply_baptist_wording(banks)
    for level, rows in banks.items():
        path = DESTINATION / f'{level}.jsonl'
        data = ''.join(json.dumps(row, ensure_ascii=False, separators=(',', ':')) + '\n' for row in rows)
        if args.check:
            if path.read_text(encoding='utf-8') != data:
                raise ValueError(f'{path} differs from the generated question bank')
        else:
            path.write_text(data, encoding='utf-8')
        print(f'{level}: {len(rows)} questions, {len({row["source"]["bookNumber"] for row in rows})} books')

if __name__ == '__main__':
    main()

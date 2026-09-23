from app.classify import feature_flags, word_count
from app.embed import Embedder


def test_feature_flags_question_and_urgency():
    f = feature_flags("Is this urgent ASAP?")
    assert f["has_question"] == 1.0
    assert f["urgency_kw"] == 1.0


def test_word_count():
    assert word_count("") == 0
    assert word_count("thik ache") == 2


def test_hash_embedder_normalized():
    e = Embedder()
    # Force hashing path
    e._st = None
    e.backend = "hashing"
    v = e.embed(["hello world", "hello world"])
    assert len(v) == 2
    assert len(v[0]) == e.dim
    assert abs(sum(x * x for x in v[0]) - 1.0) < 1e-6
    assert v[0] == v[1]

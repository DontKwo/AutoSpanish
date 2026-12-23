use std::collections::{BTreeMap, HashMap, HashSet};
use std::sync::OnceLock;

use crate::normalize::strip_accents;
use crate::types::{
    ConjugationResult, DictionaryEntry, EnrichedGrammar, FalseFriendEntry, Gender,
    IrregularVerbData, PartOfSpeech, PrepositionPairingEntry, RegionalVariantEntry, SerEstarEntry,
    TranslationDirection,
};

const FEMININE_SUFFIXES: &[&str] = &["ción", "sión", "dad", "tud", "umbre"];
const SPANISH_ENDINGS: &[&str] = &[
    "ción", "sión", "dad", "tud", "umbre", "mente", "ando", "iendo", "amos", "emos", "imos",
    "aba", "ía", "ará", "erá", "irá",
];
const REFLEXIVE_PRONOUNS: [&str; 6] = ["me ", "te ", "se ", "nos ", "os ", "se "];

const IRREGULAR_VERBS_JSON: &str =
    include_str!("../../../app/src/main/assets/irregular_verbs.json");
const FALSE_FRIENDS_JSON: &str = include_str!("../../../app/src/main/assets/false_friends.json");
const SER_ESTAR_JSON: &str =
    include_str!("../../../app/src/main/assets/ser_estar_adjectives.json");
const PREPOSITION_PAIRINGS_JSON: &str =
    include_str!("../../../app/src/main/assets/preposition_pairings.json");
const REGIONAL_VARIANTS_JSON: &str =
    include_str!("../../../app/src/main/assets/regional_variants.json");

const COMMON_WORDS_TEXT: &str = "\
el la los las un una unos unas de a en que y es se no te lo le da su por con para \
mi tu su nos les como más pero sus le ya o este sí porque esta entre cuando muy \
sin sobre también me hasta hay donde quien desde todo nos durante todos uno les \
ni contra otros ese eso ante ellos e esto mí antes algunos qué unos yo también \
soy eres somos son era eras eramos eran fui fuiste fue fuimos fueron seré serás \
sera seremos serán tengo tienes tiene tenemos tienen tenía tenías tenía teníamos \
tenían tuve tuviste tuvo tuvimos tuvieron voy vas va vamos van iba ibas iba \
ibamos iban fui fuiste fue fuimos fueron iré irás irá iremos irán hago haces \
hace hacemos hacen hacía hacías hacíamos hacían hice hiciste hizo hicimos \
hicieron haré harás hará haremos harán digo dices dice decimos dicen decía \
decías decíamos decían dije dijiste dijo dijimos dijeron diré dirás dirá \
diremos dirán veo ves ve vemos ven veía veías veíamos veían vi viste vio \
vimos vieron veré verás verá veremos verán quiero quieres quiere queremos \
quieren quería querías queríamos querían quise quisiste quiso quisimos \
quisieron podré podrás podrá podremos podrán puedo puedes puede podemos \
pueden podía podías podíamos podían pude pudiste pudo pudimos pudieron \
sé sabes sabe sabemos saben sabía sabías sabíamos sabían supe supiste supo \
supimos supieron vengo vienes viene venimos vienen venía venías veníamos \
venían vine viniste vino vinimos vinieron llego llegas llega llegamos llegan \
llegaba llegabas llegábamos llegaban llegué llegaste llegó llegamos llegaron \
casa perro gato libro agua amigo amiga ciudad país hombre mujer mesa silla \
puerta ventana comida tiempo día noche año mundo vida mano ojo cabeza sol luna \
estrella árbol flor escuela colegio trabajo empleo dinero familia madre padre \
hermano hermana calle rey reina guerra paz amor nombre palabra música leche \
pan arroz sal fuego aire tierra mar montaña río lluvia nieve viento hora semana \
mes maestro profesor médico doctor estudiante alumno hospital hotel restaurante \
juego equipo carta teléfono computadora historia cuento voz cara corazón sangre \
hueso piel pelo cabello brazo pie boca nariz diente correr comer beber hablar \
tener ir venir ver mirar saber conocer pensar creer entender comprender leer \
escribir dormir caminar andar nadar cantar bailar jugar estudiar aprender \
enseñar comprar vender pagar cocinar limpiar lavar abrir cerrar ayudar \
necesitar preguntar pedir responder contestar llamar llegar entrar vivir morir \
crecer cambiar llevar traer dar recibir encontrar perder ganar romper construir \
caer sonreír reír llorar sentir recordar olvidar decidir explicar viajar seguir \
volver regresar conducir manejar empujar tirar lanzar tocar besar abrazar odiar \
amar casarse nacer cortar pintar dibujar gritar escuchar oír oler probar contar \
medir pesar llenar vaciar vestirse ducharse bañarse afeitarse hornear freír \
hervir congelar quemar cubrir esconder revelar descubrir inventar crear \
destruir reparar arreglar plantar alimentar levantar bajar colgar atar \
conectar empezar comenzar terminar acabar parar detener continuar repetir \
quedarse salir mudarse visitar saludar presentar invitar aceptar rechazar \
prometer mentir advertir sugerir recomendar quejarse disculparse perdonar \
agradecer felicitar grande pequeño bueno malo nuevo viejo joven hermoso feo \
caliente frío alto corto largo pobre fácil difícil importante diferente lleno \
oscuro dulce valiente cansado enfermo libre verdadero cierto falso posible \
necesario moderno público privado especial rojo azul verde amarillo negro \
blanco limpio mojado seco suave duro profundo ancho estrecho grueso delgado \
áspero afilado ruidoso callado tranquilo silencioso famoso popular caro barato \
generoso amable cruel honesto amistoso cortés grosero orgulloso celoso curioso \
perezoso activo calmado nervioso preocupado confundido sorprendido aburrido \
cómodo incómodo saludable sano redondo cuadrado recto vacío pesado ligero \
fuerte débil rico casado soltero embarazada vivo muerto despierto dormido \
hambriento sediento gordo flaco rápido lento siempre nunca aquí allí hoy \
mañana ayer bien otra vez también ya todavía pronto tarde temprano lejos cerca \
finalmente probablemente casi juntos solo afuera dentro arriba abajo adelante \
atrás quien que donde cuando por como pero porque si aunque uno dos tres cuatro \
cinco seis siete ocho nueve diez cien mil primero segundo tercero último mucho \
poco todo nada algo alguien nadie cualquier cada otro mismo tal tanto varios \
ese esa aquel aquella este esta cual cuyo mío tuyo suyo nuestro vuestro \
manera modo forma camino vía paso derecho justo trabajo empleo poder línea fin \
final parte lado momento cosa persona gente idea número punto lugar sitio nivel \
razón motivo cuidado esfuerzo policía precio pueblo aldea fiesta partido \
mercado feliz contento triste alegre enojado furioso asustado sorprendido \
carne pollo pescado huevo queso mantequilla yogur cereal sopa ensalada postre \
pastel galleta chocolate helado café té vino cerveza jugo zumo refresco \
tenedor cuchillo cuchara plato taza vaso botella servilleta mantel \
camisa pantalón pantalones falda vestido chaqueta chaleco abrigo suéter \
bufanda guantes gorra sombrero cinturón corbata calcetín media ropa \
zapato bota sandalia pijama traje \
sofá sillón cama armario cómoda escritorio estante lámpara alfombra cortina \
espejo cuadro reloj televisor radio nevera refrigerador horno estufa \
lavadora secadora aspiradora \
perro gato pájaro caballo vaca cerdo oveja cabra pollo gallina pato ganso \
conejo ratón rata león tigre oso lobo zorro ciervo elefante jirafa mono \
serpiente lagarto rana tortuga pez tiburón ballena delfín pulpo cangrejo \
abeja hormiga mosca mosquito araña gusano \
rojo azul verde amarillo negro blanco gris marrón naranja morado rosa \
violeta dorado plateado \
uno dos tres cuatro cinco seis siete ocho nueve diez once doce trece catorce \
quince veinte treinta cuarenta cincuenta cien mil millón primero segundo \
tercero cuarto quinto último próximo pasado siguiente \
lunes martes miércoles jueves viernes sábado domingo \
enero febrero marzo abril mayo junio julio agosto septiembre octubre \
noviembre diciembre primavera verano otoño invierno \
madre padre mamá papá hijo hija hermano hermana abuelo abuela nieto nieta \
tío tía primo prima sobrino sobrina esposo esposa novio novia bebé \
médico doctor enfermero abogado ingeniero policía bombero soldado piloto \
cocinero camarero mesero granjero pescador carpintero peluquero \
cabeza cara ojo oreja nariz boca diente lengua cuello hombro brazo mano \
dedo pierna rodilla tobillo pie espalda pecho estómago vientre \
enfermo sano cansado dormido despierto hambriento sediento contento triste \
enojado asustado sorprendido nervioso tranquilo aburrido emocionado \
avión barco tren autobús bicicleta motocicleta camión taxi metro \
aeropuerto estación puerto carretera autopista \
sol luna estrella cielo nube lluvia nieve viento tormenta trueno relámpago \
niebla hielo calor frío húmedo seco \
grande pequeño alto bajo largo corto ancho estrecho pesado ligero \
nuevo viejo joven bonito guapo lindo feo rico pobre limpio sucio \
fácil difícil rápido lento fuerte débil caliente frío duro blando \
mucho poco todo nada bien mal más menos siempre nunca hoy ayer mañana \
temprano tarde pronto ahora antes después aquí allí cerca lejos dentro fuera \
computadora ordenador internet correo mensaje aplicación pantalla \
teclado ratón impresora cámara batería cargador \
casa apartamento edificio piso techo pared suelo escalera ascensor jardín \
garaje patio balcón terraza \
cuarto poder café chico maestro hecho fin cuidado cerdo vestido vaso abrigo \
pesado llenar empezar salir rechazar perdonar hermoso famoso saludable \
rápidamente pronto finalmente afuera aunque quedar qué habitación derecho \
razón niño policía teléfono dormitorio colina hierba pasto hoja tomate carne \
vestirse casarse divorciarse nacer escuchar desvestirse ducharse bañarse \
afeitarse descubrir romper rasgar bajar dejar caer cerrar llave abrir \
quedarse discrepar disculparse profundo ruidoso \
recto embarazada juntos solo atrás arriba doquiera dondequiera \
universidad facultad matriculado profesor profesora nación mente \
princesa príncipe lentamente despacio desvestir ducha duchar afeitar embarazado";

pub struct StaticGrammarAssets {
    pub irregular_verbs: BTreeMap<String, IrregularVerbData>,
    pub false_friends: HashMap<String, FalseFriendEntry>,
    pub ser_estar_adjectives: HashMap<String, SerEstarEntry>,
    pub preposition_pairings: HashMap<String, PrepositionPairingEntry>,
    pub regional_variants: HashMap<String, RegionalVariantEntry>,
    pub common_words: HashSet<&'static str>,
}

static STATIC_ASSETS: OnceLock<StaticGrammarAssets> = OnceLock::new();

/// Loads embedded static grammar tables once cleanly without runtime disk I/O.
pub fn static_assets() -> &'static StaticGrammarAssets {
    STATIC_ASSETS.get_or_init(|| {
        let irregular_verbs: BTreeMap<String, IrregularVerbData> =
            serde_json::from_str(IRREGULAR_VERBS_JSON).unwrap_or_default();
        let ff_list: Vec<FalseFriendEntry> =
            serde_json::from_str(FALSE_FRIENDS_JSON).unwrap_or_default();
        let se_list: Vec<SerEstarEntry> =
            serde_json::from_str(SER_ESTAR_JSON).unwrap_or_default();
        let pp_list: Vec<PrepositionPairingEntry> =
            serde_json::from_str(PREPOSITION_PAIRINGS_JSON).unwrap_or_default();
        let rv_list: Vec<RegionalVariantEntry> =
            serde_json::from_str(REGIONAL_VARIANTS_JSON).unwrap_or_default();

        StaticGrammarAssets {
            irregular_verbs,
            false_friends: ff_list
                .into_iter()
                .map(|item| (item.spanish.to_lowercase(), item))
                .collect(),
            ser_estar_adjectives: se_list
                .into_iter()
                .map(|item| (item.word.to_lowercase(), item))
                .collect(),
            preposition_pairings: pp_list
                .into_iter()
                .map(|item| (item.verb.to_lowercase(), item))
                .collect(),
            regional_variants: rv_list
                .into_iter()
                .map(|item| (item.latam.to_lowercase(), item))
                .collect(),
            common_words: COMMON_WORDS_TEXT.split_whitespace().collect(),
        }
    })
}

pub fn resolve_gender(noun_singular: &str) -> (Gender, &'static str) {
    let lower = noun_singular.to_lowercase();
    if FEMININE_SUFFIXES.iter().any(|suf| lower.ends_with(suf)) || lower.ends_with('a') {
        (Gender::Feminine, "la")
    } else {
        (Gender::Masculine, "el")
    }
}

pub fn pluralize(noun_singular: &str) -> String {
    if noun_singular.is_empty() {
        return String::new();
    }
    if let Some(stem) = noun_singular.strip_suffix('z') {
        return format!("{stem}ces");
    }
    if ["á", "é", "í", "ó", "ú"]
        .iter()
        .any(|vowel| noun_singular.ends_with(vowel))
    {
        return format!("{noun_singular}es");
    }
    let last_char = noun_singular.chars().last().unwrap_or_default();
    if "aeiouAEIOU".contains(last_char) {
        format!("{noun_singular}s")
    } else {
        format!("{noun_singular}es")
    }
}

pub fn to_plural_article(article: &str) -> &str {
    match article {
        "el" => "los",
        "la" => "las",
        other => other,
    }
}

pub fn resolve_adjective_feminine(masculine_base: &str) -> String {
    let lower = masculine_base.to_lowercase();
    if lower.ends_with('o') {
        let mut prefix = masculine_base.to_string();
        prefix.pop();
        format!("{prefix}a")
    } else if lower.ends_with("án") {
        let prefix = &masculine_base[..masculine_base.len() - "án".len()];
        format!("{prefix}ana")
    } else if lower.ends_with("ón") {
        let prefix = &masculine_base[..masculine_base.len() - "ón".len()];
        format!("{prefix}ona")
    } else if lower.ends_with("ín") {
        let prefix = &masculine_base[..masculine_base.len() - "ín".len()];
        format!("{prefix}ina")
    } else if lower.ends_with("or") {
        format!("{masculine_base}a")
    } else {
        masculine_base.to_string()
    }
}

fn prepend_reflexive(forms: Vec<String>) -> Vec<String> {
    forms
        .into_iter()
        .enumerate()
        .map(|(i, form)| {
            if let Some(pronoun) = REFLEXIVE_PRONOUNS.get(i) {
                format!("{pronoun}{form}")
            } else {
                form
            }
        })
        .collect()
}

/// Conjugates a Spanish infinitive across regular and irregular paradigms, including reflexives.
pub fn conjugate(
    infinitive: &str,
    irregular_verbs: Option<&BTreeMap<String, IrregularVerbData>>,
) -> ConjugationResult {
    let table = irregular_verbs.unwrap_or(&static_assets().irregular_verbs);
    let lower = infinitive.to_lowercase();
    let is_reflexive = lower.ends_with("se") && lower.chars().count() > 3;
    let base = if is_reflexive {
        &lower[..lower.len() - 2]
    } else {
        lower.as_str()
    };

    if let Some(irr) = table.get(base).or_else(|| table.get(&lower)) {
        let mut raw = BTreeMap::new();
        raw.insert("present".to_string(), irr.present.clone());
        raw.insert(
            "preterite".to_string(),
            irr.preterite.clone().unwrap_or_default(),
        );
        raw.insert(
            "imperfect".to_string(),
            irr.imperfect.clone().unwrap_or_default(),
        );
        raw.insert("future".to_string(), irr.future.clone().unwrap_or_default());

        let conjugations = if is_reflexive {
            raw.into_iter()
                .map(|(tense, forms)| (tense, prepend_reflexive(forms)))
                .collect()
        } else {
            raw
        };
        return ConjugationResult {
            is_reflexive,
            irregularity_type: Some(irr.kind.clone()),
            conjugations,
        };
    }

    let regular = generate_regular(base);
    let conjugations = if is_reflexive {
        regular
            .into_iter()
            .map(|(tense, forms)| (tense, prepend_reflexive(forms)))
            .collect()
    } else {
        regular
    };

    ConjugationResult {
        is_reflexive,
        irregularity_type: None,
        conjugations,
    }
}

/// Generates regular Spanish verb forms across 6 tenses matching `ConjugationEngineTest`.
pub fn generate_regular(infinitive: &str) -> BTreeMap<String, Vec<String>> {
    if infinitive.chars().count() < 3 {
        return BTreeMap::new();
    }
    let split_idx = infinitive.len().saturating_sub(2);
    if !infinitive.is_char_boundary(split_idx) {
        return BTreeMap::new();
    }
    let (stem, ending) = (&infinitive[..split_idx], &infinitive[split_idx..]);

    let present_endings = match ending {
        "ar" => ["o", "as", "a", "amos", "áis", "an"],
        "er" => ["o", "es", "e", "emos", "éis", "en"],
        "ir" => ["o", "es", "e", "imos", "ís", "en"],
        _ => return BTreeMap::new(),
    };
    let preterite_endings = match ending {
        "ar" => ["é", "aste", "ó", "amos", "asteis", "aron"],
        _ => ["í", "iste", "ió", "imos", "isteis", "ieron"],
    };
    let imperfect_endings = match ending {
        "ar" => ["aba", "abas", "aba", "ábamos", "abais", "aban"],
        _ => ["ía", "ías", "ía", "íamos", "íais", "ían"],
    };
    let future_endings = ["é", "ás", "á", "emos", "éis", "án"];
    let conditional_endings = ["ía", "ías", "ía", "íamos", "íais", "ían"];
    let subjunctive_endings = match ending {
        "ar" => ["e", "es", "e", "emos", "éis", "en"],
        _ => ["a", "as", "a", "amos", "áis", "an"],
    };

    let apply = |base: &str, suffixes: [&str; 6]| -> Vec<String> {
        suffixes.iter().map(|suf| format!("{base}{suf}")).collect()
    };

    let mut out = BTreeMap::new();
    out.insert("present".to_string(), apply(stem, present_endings));
    out.insert("preterite".to_string(), apply(stem, preterite_endings));
    out.insert("imperfect".to_string(), apply(stem, imperfect_endings));
    out.insert("future".to_string(), apply(infinitive, future_endings));
    out.insert(
        "conditional".to_string(),
        apply(infinitive, conditional_endings),
    );
    out.insert(
        "subjunctive_present".to_string(),
        apply(stem, subjunctive_endings),
    );
    out
}

/// Drops Wiktionary editorial label fragments cleanly from sourced example sentences.
pub fn filter_example_sentences(raw: &[String]) -> Vec<String> {
    const LABEL_PREFIXES: &[&str] = &[
        "near-synonym:",
        "near-synonyms:",
        "coordinate term:",
        "coordinate terms:",
        "synonym:",
        "synonyms:",
        "antonym:",
        "antonyms:",
        "hyponym:",
        "hyponyms:",
        "hypernym:",
        "hypernyms:",
        "meronym:",
        "meronyms:",
        "holonym:",
        "holonyms:",
        "troponym:",
        "troponyms:",
        "derived term:",
        "derived terms:",
        "related term:",
        "related terms:",
        "translation:",
        "translations:",
        "see also:",
    ];

    raw.iter()
        .map(|line| line.trim())
        .filter(|trimmed| {
            if trimmed.is_empty() {
                return false;
            }
            let lower = trimmed.to_lowercase();
            !LABEL_PREFIXES.iter().any(|prefix| lower.starts_with(prefix))
        })
        .map(ToString::to_string)
        .collect()
}

/// Enriches a word with gender, plurals, conjugations, false-friend warnings, and regional hints.
pub fn enrich_grammar(
    spanish: &str,
    _english_meanings: &[String],
    pos: PartOfSpeech,
    dict_entry: Option<&DictionaryEntry>,
    reverse_synonyms: &[String],
) -> EnrichedGrammar {
    let assets = static_assets();
    let lower = spanish.to_lowercase();
    let candidates = [
        Some(lower.as_str()),
        dict_entry.and_then(|entry| entry.feminine_form.as_deref()),
        dict_entry.and_then(|entry| entry.masculine_form.as_deref()),
    ];
    let false_friend = candidates
        .iter()
        .flatten()
        .find_map(|form| assets.false_friends.get(&form.to_lowercase()))
        .map(|entry| {
            format!(
                "Looks like English \"{}\" but means \"{}\". ({})",
                entry.look_like_english, entry.actual_meaning, entry.note
            )
        });
    let regional_note = candidates
        .iter()
        .flatten()
        .find_map(|form| assets.regional_variants.get(&form.to_lowercase()))
        .map(|entry| format!("In Spain, often \"{}\" instead. {}", entry.spain, entry.note));

    let sourced_synonyms = dict_entry
        .and_then(|entry| entry.synonyms.as_ref())
        .filter(|syns| !syns.is_empty());
    let synonyms = match sourced_synonyms {
        Some(v) => v.clone(),
        None => reverse_synonyms.to_vec(),
    };

    match pos {
        PartOfSpeech::Noun => enrich_noun(
            spanish,
            dict_entry,
            false_friend,
            regional_note,
            synonyms,
        ),
        PartOfSpeech::Adjective => enrich_adjective(
            spanish,
            dict_entry,
            false_friend,
            regional_note,
            synonyms,
        ),
        PartOfSpeech::Verb => enrich_verb(
            spanish,
            dict_entry,
            false_friend,
            regional_note,
            synonyms,
        ),
        _ => EnrichedGrammar {
            false_friend_warning: false_friend,
            regional_note,
            synonyms,
            ..Default::default()
        },
    }
}

fn enrich_noun(
    spanish: &str,
    dict_entry: Option<&DictionaryEntry>,
    false_friend: Option<String>,
    regional_note: Option<String>,
    synonyms: Vec<String>,
) -> EnrichedGrammar {
    if let Some(entry) = dict_entry.filter(|e| e.profession) {
        let plural = entry
            .plural_form
            .clone()
            .unwrap_or_else(|| pluralize(spanish));
        if entry.invariable {
            return EnrichedGrammar {
                gender: Gender::None,
                article: Some("el/la".to_string()),
                plural: Some(plural),
                false_friend_warning: false_friend,
                regional_note,
                synonyms,
                ..Default::default()
            };
        }
        if entry.feminine_form.is_some() {
            return EnrichedGrammar {
                gender: Gender::Masculine,
                article: Some("el".to_string()),
                plural: Some(plural),
                counterpart_form: entry.feminine_form.clone(),
                false_friend_warning: false_friend,
                regional_note,
                synonyms,
                ..Default::default()
            };
        }
        if entry.masculine_form.is_some() {
            return EnrichedGrammar {
                gender: Gender::Feminine,
                article: Some("la".to_string()),
                plural: Some(plural),
                counterpart_form: entry.masculine_form.clone(),
                false_friend_warning: false_friend,
                regional_note,
                synonyms,
                ..Default::default()
            };
        }
    }

    let (gender, article) = match dict_entry.and_then(|entry| entry.gender.as_deref()) {
        Some("m") => (Gender::Masculine, "el"),
        Some("f") => (Gender::Feminine, "la"),
        _ => resolve_gender(spanish),
    };
    let plural = dict_entry
        .and_then(|entry| entry.plural_form.clone())
        .unwrap_or_else(|| pluralize(spanish));

    EnrichedGrammar {
        gender,
        article: Some(article.to_string()),
        plural: Some(plural),
        false_friend_warning: false_friend,
        regional_note,
        synonyms,
        ..Default::default()
    }
}

fn enrich_adjective(
    spanish: &str,
    dict_entry: Option<&DictionaryEntry>,
    false_friend: Option<String>,
    regional_note: Option<String>,
    synonyms: Vec<String>,
) -> EnrichedGrammar {
    let ser_estar = static_assets()
        .ser_estar_adjectives
        .get(&spanish.to_lowercase())
        .map(|it| format!("ser = {}  /  estar = {}", it.ser, it.estar));

    let counterpart = match dict_entry {
        Some(e) if e.invariable => None,
        Some(e) if e.feminine_form.is_some() => e
            .feminine_form
            .as_ref()
            .filter(|f| f.as_str() != spanish)
            .cloned(),
        _ => {
            let fem = resolve_adjective_feminine(spanish);
            if fem != spanish {
                Some(fem)
            } else {
                None
            }
        }
    };

    EnrichedGrammar {
        counterpart_form: counterpart,
        ser_estar_hint: ser_estar,
        false_friend_warning: false_friend,
        regional_note,
        synonyms,
        ..Default::default()
    }
}

fn enrich_verb(
    spanish: &str,
    dict_entry: Option<&DictionaryEntry>,
    false_friend: Option<String>,
    regional_note: Option<String>,
    synonyms: Vec<String>,
) -> EnrichedGrammar {
    let lower = spanish.to_lowercase();
    let sourced = dict_entry.and_then(|entry| entry.conjugation_table.as_ref()).filter(|table| !table.is_empty());

    let (is_reflexive, base_for_lookup, irregularity_type, conjugations) = match sourced {
        Some(table) => {
            let refl = lower.ends_with("se") && lower.chars().count() > 3;
            let base = if refl {
                &lower[..lower.len() - 2]
            } else {
                lower.as_str()
            };
            (refl, base.to_string(), None, table.clone())
        }
        None => {
            let conj = conjugate(spanish, None);
            let base = if conj.is_reflexive {
                lower[..lower.len() - 2].to_string()
            } else {
                lower.clone()
            };
            (
                conj.is_reflexive,
                base,
                conj.irregularity_type,
                conj.conjugations,
            )
        }
    };

    let preposition_pairing = static_assets()
        .preposition_pairings
        .get(&base_for_lookup)
        .map(|it| format!("{} {}: {}", it.verb, it.preposition, it.meaning));

    EnrichedGrammar {
        is_reflexive,
        irregularity_type,
        conjugations,
        false_friend_warning: false_friend,
        regional_note,
        synonyms,
        preposition_pairing,
        ..Default::default()
    }
}

pub fn detect_direction(
    raw_input: &str,
    in_spanish: bool,
    in_english: bool,
) -> Option<TranslationDirection> {
    let trimmed = raw_input.trim();
    if trimmed.is_empty() || trimmed.contains(' ') {
        return None;
    }
    if in_spanish && in_english {
        return None;
    }
    if in_spanish {
        return Some(TranslationDirection::EsToEn);
    }
    if in_english {
        return Some(TranslationDirection::EnToEs);
    }
    let lower = trimmed.to_lowercase();
    if lower.chars().any(|ch| "áéíóúñü¿¡".contains(ch)) || SPANISH_ENDINGS.iter().any(|suf| lower.ends_with(suf)) {
        return Some(TranslationDirection::EsToEn);
    }
    let _ = strip_accents(&lower);
    None
}

pub fn is_noop_translation(input: &str, candidate: &str) -> bool {
    input.trim().to_lowercase() == candidate.trim().to_lowercase()
}

pub fn guess_pos(spanish: &str, multi_word: bool) -> PartOfSpeech {
    if multi_word {
        return PartOfSpeech::Other;
    }
    let lower = spanish.to_lowercase();
    let is_verb = lower.chars().count() > 2 && (lower.ends_with("ar") || lower.ends_with("er") || lower.ends_with("ir"));
    let is_adj = ["oso", "osa", "ico", "ica", "ble", "ivo", "iva"].iter().any(|suf| lower.ends_with(suf));
    let is_noun = lower.ends_with('o') || lower.ends_with('a') || SPANISH_ENDINGS.iter().any(|suf| lower.ends_with(suf));
    if lower.ends_with("mente") {
        PartOfSpeech::Adverb
    } else if is_verb {
        PartOfSpeech::Verb
    } else if is_adj {
        PartOfSpeech::Adjective
    } else if is_noun {
        PartOfSpeech::Noun
    } else {
        PartOfSpeech::Other
    }
}

/// Extracts unique lowercase alphabetic Spanish tokens (min length 2) from paragraph input.
pub fn extract_paragraph_words(paragraph: &str) -> Vec<String> {
    let mut seen = HashSet::new();
    let mut out = Vec::new();
    let mut current = String::new();

    let mut flush = |buf: &mut String| {
        if buf.chars().count() >= 2 {
            let lower = buf.to_lowercase();
            if seen.insert(lower.clone()) {
                out.push(lower);
            }
        }
        buf.clear();
    };

    for ch in paragraph.chars() {
        if ch.is_alphabetic() {
            current.push(ch);
        } else if !current.is_empty() {
            flush(&mut current);
        }
    }
    if !current.is_empty() {
        flush(&mut current);
    }
    out
}

# -*- coding: utf-8 -*-
"""Generic unification engine (no per-mod adaptation).
Builds equivalence classes from audit features (same display name + usage + canonical tags),
auto-derives canonical tag additions / synthetic tags and recipe ingredient alternatives,
then packages a global data-only NeoForge mod jar.
Runtime-invalid item IDs are supplied via ghosts.json from a validation-tag probe.
"""
import json,re,sys,shutil,zipfile,hashlib,argparse,os
from pathlib import Path
from collections import defaultdict
sys.stdout.reconfigure(encoding='utf-8',errors='replace')
# Public archive version: all inputs/outputs are relative to this file.
# Required private audit inputs are NOT shipped; see ../inputs/README.md.
ROOT=Path(__file__).resolve().parent
AUDIT=Path(os.environ.get('UNIFY_AUDIT_DIR', str(ROOT/'inputs'/'modpack-static-audit')))
SRC_DATA=Path(os.environ.get('UNIFY_RESTORE_DATA', str(ROOT/'inputs'/'restore-datapack'/'data')))
ENGINE=Path(os.environ.get('UNIFY_WORK_DIR', str(ROOT/'work')))
GHOSTS=ROOT/'ghosts.json'

# ---------- generic policy (not per-mod) ----------
GENERIC_NAMES={'music disc','banner pattern','smithing template','example item','note','pottery sherd','armor trim template','fishing rod','bucket','disc','pattern','template'}
NON_INGREDIENT_NAMES={'cutting board','steamer','frying pan','freezer','plate','blueberry bush','cooking pot','skillet'}
INGREDIENT_WORDS={'tomato','cucumber','ginger','onion','garlic','pepper','lemon','lime','orange','apple','banana','peach','pear','grape','melon','berry','coconut','rice','corn','soy','bean','peas','potato','carrot','cabbage','lettuce','spinach','mushroom','flour','dough','bread','butter','cheese','milk','egg','salt','sugar','honey','tofu','coffee','tea','cocoa','chocolate','candy','cane','champagne','wine','beer','juice','jam','syrup','sauce','oil','vinegar','noodle','pasta','soup','stew','pie','cake','cookie','popcorn','meat','beef','pork','ham','bacon','chicken','mutton','fish','cod','salmon','squid','calamari','crab','clam','shrimp','tentacle','hide','shell','knife','knives','ingot','nugget','dust','plate','gear','rod','ore','crystal','gem','fuel','crate','planks','plank','log','wood','leaves','sapling','stripped','pressure','boat','button','fence','sign','slab','stairs','trapdoor','door','sand','sandstone','rope','ice','seed','crop','vegetable','fruit','spice'}
BROAD_TAGS={'c:foods','c:drinks','c:tools','c:storage_blocks','c:ingots','c:nuggets','c:ores','c:raw_materials','c:dusts','c:gems','c:rods','c:raw_meats','c:crops','c:seeds','c:vegetables','c:fruits','c:foods/raw_meat','c:foods/cooked_meat','c:foods/soups','c:foods/sweets','minecraft:planks','minecraft:logs','minecraft:flowers','minecraft:saplings','c:wooden_rods','c:eggs','c:foods/edible_when_placed','c:foods/food_poisoning','c:foods/raw_fish','c:foods/cooked_fish','c:enchantables','c:shears','c:tools/melee_weapon'}
COMMON_NS={'c','forge','neoforge','common'}

def singular(w):
    w=w.lower()
    irregular={'knives':'knife','leaves':'leaf','berries':'berry','cookies':'cookie','tomatoes':'tomato','potatoes':'potato','loaves':'loaf','fish':'fish'}
    if w in irregular: return irregular[w]
    if w.endswith('ies') and len(w)>3: return w[:-3]+'y'
    if w.endswith('ves') and len(w)>3: return w[:-3]+'f'
    if w.endswith('s') and not w.endswith('ss') and len(w)>2: return w[:-1]
    return w
def tokens(s):
    return [singular(x) for x in re.split(r'[^a-z0-9]+',(s or '').lower()) if x]
def slugify(s):
    return re.sub(r'[^a-z0-9]+','_',(s or '').lower()).strip('_') or 'class'

def build(args):
    ghosts=set(json.loads(GHOSTS.read_text(encoding='utf-8'))) if GHOSTS.exists() else set()
    if args.ghosts:
        ghosts |= set(args.ghosts)
    if ENGINE.exists(): shutil.rmtree(ENGINE)
    ENGINE.mkdir(parents=True)
    enriched=json.loads((AUDIT/'item_same_name_enriched.json').read_text(encoding='utf-8'))
    tag_groups=json.loads((AUDIT/'item_tag_overlap_groups.json').read_text(encoding='utf-8'))
    tag_members={g['tag']:set(m['id'] for m in g['members']) for g in tag_groups}
    # build equivalence classes from same-name groups, filtering generic/non-ingredient classes and invalid ids
    classes=[]; skipped=[]
    for g in enriched:
        name=g['display_name']; nn=g['normalized_name']
        if nn in GENERIC_NAMES or name.lower() in GENERIC_NAMES:
            skipped.append({'name':name,'reason':'generic/placeholder display name'}); continue
        tl=tokens(name); head=tl[-1] if tl else ''
        if 'spawn egg' in nn:
            skipped.append({'name':name,'reason':'spawn egg display class'}); continue
        if not any((tok in INGREDIENT_WORDS) or tok.endswith('berry') for tok in tl):
            skipped.append({'name':name,'reason':'not an ingredient/material/tool-like class (generic policy)'}); continue
        members=[m for m in g['members'] if m['id'] not in ghosts]
        nss=sorted(set(m['id'].split(':',1)[0] for m in members))
        if len(members)<2 or len(nss)<2:
            skipped.append({'name':name,'reason':'fewer than 2 valid cross-namespace members','members':[m['id'] for m in g['members']]}); continue
        if any(k in ('knife','sword','pickaxe','axe','shovel','hoe','hammer','wrench') for k in tl): form='tool'
        elif any(k in ('plank','planks','log','logs','wood','boat','button','fence','gate','sign','slab','stairs','trapdoor','door','pressure','leaves','sapling') for k in tl): form='woodset'
        elif any(k in ('seed','seeds','sapling','bush') for k in tl): form='plant'
        else: form='item'
        usable=[m for m in members if m['direct_input_recipes']>0 or m['tag_mediated_recipes']>0]
        classes.append({'name':name,'normalized':nn,'slug':slugify(name),'form':form,'head':head,'members':members,'namespaces':nss,
                        'direct_total':sum(m['direct_input_recipes'] for m in members),'tag_total':sum(m['tag_mediated_recipes'] for m in members),
                        'usable_ids':[m['id'] for m in usable]})
    # select member ids per class; add canonical tag memberships
    tag_adds=defaultdict(list); synthetic={}; class_records=[]; validation_ids=set(); modifier_groups=[]
    for c in classes:
        cid=[m['id'] for m in c['members']]
        cset=set(cid); cname_norm='_'.join(tokens(c['name']))
        cand=[]
        for t,tm in tag_members.items():
            ns=t.split(':',1)[0]
            if ns not in COMMON_NS or t in BROAD_TAGS: continue
            inter=tm & cset
            if not inter: continue
            missing=[i for i in cid if i not in tm]
            leaf=t.split(':',1)[1].split('/')[-1]
            leaf_tokens=[singular(x) for x in leaf.split('_')]
            exact = (cname_norm==leaf or cname_norm=='_'.join(leaf_tokens))
            head_match = c['head'] in leaf_tokens
            ratio = len(inter)/len(cid)
            selected = exact or head_match or ratio>=0.5
            cand.append({'tag':t,'covered':len(inter),'total':len(cid),'missing':missing,'exact':exact,'head_match':head_match,'ratio':round(ratio,2),'selected':selected})
        selected_tags=[]
        for x in cand:
            if x['selected']:
                if x['missing']: tag_adds[x['tag']].extend(x['missing'])
                selected_tags.append(x['tag'])
        allow_mod = len(c['usable_ids'])>=2 and len(set(i.split(':',1)[0] for i in c['usable_ids']))>=2 and c['normalized'] not in NON_INGREDIENT_NAMES
        synth=None
        if not selected_tags and allow_mod:
            synth='maidtweaks:unified/'+c['slug']
            synthetic[synth]=cid
            selected_tags=[synth]
        if allow_mod:
            mods=[]
            for aid in c['usable_ids']:
                for bid in c['usable_ids']:
                    if aid!=bid: mods.append({'type':'add_alternative','ingredients':aid,'alternative':{'item':bid}})
            modifier_groups.append({'name':c['name'],'slug':c['slug'],'members':c['usable_ids'],'modifiers':mods})
        for t in selected_tags:
            validation_ids.update(tag_adds.get(t,[])); validation_ids.update(synthetic.get(t,[]))
        if allow_mod: validation_ids.update(c['usable_ids'])
        class_records.append({'name':c['name'],'slug':c['slug'],'form':c['form'],'namespaces':c['namespaces'],'members':cid,'usable_members':c['usable_ids'],
                              'candidate_tags':cand,'selected_tags':selected_tags,'synthetic_tag':synth,'modifier_group':allow_mod})
    # write data files
    data_root=ENGINE/'generated/data'
    # copy 4 restored vanilla recipes from audit source data
    for f in (SRC_DATA/'minecraft/recipe').glob('*.json'):
        out=data_root/'minecraft/recipe'/f.name; out.parent.mkdir(parents=True,exist_ok=True); shutil.copy2(f,out)
    # tag files (additive; merge duplicates)
    tag_files=[]
    for t,vals in sorted(tag_adds.items()):
        uniq=sorted(set(vals))
        if not uniq: continue
        ns,path=t.split(':',1)
        out=data_root/ns/'tags/item'/(path+'.json'); out.parent.mkdir(parents=True,exist_ok=True)
        out.write_text(json.dumps({'replace':False,'values':uniq},ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
        tag_files.append((t,uniq))
    for t,vals in sorted(synthetic.items()):
        ns,path=t.split(':',1)
        out=data_root/ns/'tags/item'/(path+'.json'); out.parent.mkdir(parents=True,exist_ok=True)
        out.write_text(json.dumps({'replace':False,'values':sorted(set(vals))},ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
        tag_files.append((t,sorted(set(vals))))
    # recipe modifier files
    for i,g in enumerate(modifier_groups,1):
        out=data_root/'maidtweaks_unification/recipe_modifier'/('g%02d_%s.json' % (i,g['slug'])); out.parent.mkdir(parents=True,exist_ok=True)
        out.write_text(json.dumps({'target_recipes':'*','modifiers':g['modifiers']},ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    # probe validation tag
    if args.probe:
        out=data_root/'maidtweaks_unification/tags/item/_validate_all.json'; out.parent.mkdir(parents=True,exist_ok=True)
        out.write_text(json.dumps({'replace':False,'values':sorted(validation_ids)},indent=1)+'\n',encoding='utf-8')
    # mods.toml + jar
    version='2.0.0-probe' if args.probe else '2.0.0'
    modroot=ENGINE/'mod'; (modroot/'META-INF').mkdir(parents=True,exist_ok=True)
    toml='''modLoader = "javafml"
loaderVersion = "*"
license = "MIT"
issueTrackerURL = "https://github.com/2334732104-oss/xuerou-miaomiao-workshop"

[[mods]]
modId = "maidtweaks_unification"
version = "%s"
displayName = "MaidTweaks Unification Patch"
authors = "2334732104-oss"
description = "Auto-generated global data-only unification patch: canonical tag additions, synthetic class tags and recipe ingredient alternatives. No Java classes, no third-party jars/assets."

[[dependencies.maidtweaks_unification]]
modId = "neoforge"
type = "required"
versionRange = "[21.1,)"
ordering = "NONE"
side = "BOTH"

[[dependencies.maidtweaks_unification]]
modId = "minecraft"
type = "required"
versionRange = "[1.21.1,1.22)"
ordering = "NONE"
side = "BOTH"
''' % version
    (modroot/'META-INF/neoforge.mods.toml').write_text(toml,encoding='utf-8')
    dist=ENGINE/'dist'; dist.mkdir(exist_ok=True)
    jar=dist/('maidtweaks-unification-%s.jar' % version)
    with zipfile.ZipFile(jar,'w',zipfile.ZIP_DEFLATED) as z:
        z.write(modroot/'META-INF/neoforge.mods.toml','META-INF/neoforge.mods.toml')
        for f in sorted(data_root.rglob('*')):
            if f.is_file(): z.write(f,f.relative_to(ENGINE/'generated').as_posix())
    manifest={'version':version,'ghosts':sorted(ghosts),'classes_total':len(classes),'classes_skipped':len(skipped),'tag_additions':dict(tag_files),'synthetic_tags':synthetic,'modifier_groups':len(modifier_groups),'modifier_count':sum(len(g['modifiers']) for g in modifier_groups),'validation_ids':len(validation_ids),'jar':jar.relative_to(ENGINE).as_posix(),'jar_bytes':jar.stat().st_size,'jar_sha256':hashlib.sha256(jar.read_bytes()).hexdigest()}
    (ENGINE/'manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf-8')
    (ENGINE/'equiv_classes.json').write_text(json.dumps({'classes':class_records,'skipped':skipped},ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({k:manifest[k] for k in ['version','ghosts','classes_total','classes_skipped','modifier_groups','modifier_count','validation_ids','jar_bytes','jar_sha256']},ensure_ascii=False,indent=1))
    print('TAG ADDITIONS:')
    for t,v in tag_files: print(' ',t,'+=',v)
    return manifest

if __name__=='__main__':
    ap=argparse.ArgumentParser(); ap.add_argument('--probe',action='store_true'); ap.add_argument('--ghosts',nargs='*',default=[])
    args=ap.parse_args(); build(args)

#!/usr/bin/env python3
"""Rebuild approved houses in temp, convert, and emit candidate config. No install."""
import argparse
import hashlib
import importlib.util
import json
import re
import shutil
import tempfile
from pathlib import Path
from convert_structure import convert

ROOT=Path(__file__).resolve().parents[3]
DONORS=ROOT/"research/prefab-donors"
def load_builder():
    # Historical donor checkout is needed only for an actual conversion, not
    # importing the independent inventory checks in standalone CI.
    spec=importlib.util.spec_from_file_location("source_builder", DONORS/"stage_all_houses_qa.py")
    builder=importlib.util.module_from_spec(spec)
    spec.loader.exec_module(builder)
    return builder

def unique_object(pairs):
    result={}
    for key,value in pairs:
        if key in result: raise ValueError("Duplicate JSON key: "+key)
        result[key]=value
    return result

def read_json(path):
    return json.loads(path.read_text(encoding="utf-8"),object_pairs_hook=unique_object)

def identities(values,label):
    found=set()
    for value in values:
        if not isinstance(value,str) or not re.fullmatch(r"[a-z0-9_]+",value):
            raise ValueError("Invalid "+label+" identity: "+repr(value)[:100])
        if value in found: raise ValueError("Duplicate "+label+" identity: "+value)
        found.add(value)
    return found

def reconcile(expected,actual,label):
    missing=sorted(expected-actual)
    unexpected=sorted(actual-expected)
    if missing or unexpected:
        raise ValueError(f"{label}: missing={missing[:8]} unexpected={unexpected[:8]}")

def approved_inventory(houses,meta,choice_rows):
    expected=identities((h["id"] for h in houses),"authored house")
    if not expected: raise ValueError("Empty approved house inventory")
    reconcile(expected,identities(meta,"anchor"),"Anchor inventory drift")
    # The choice manifest can also contain stock/noncustom choices. Require
    # each approved custom house exactly once, without importing other choices.
    choice_ids=identities((row["house"] for row in choice_rows),"choice")
    missing=expected-choice_ids
    if missing: raise ValueError("Missing approved choice: "+repr(sorted(missing)[:8]))
    choices={row["house"]:row["title"] for row in choice_rows if row["house"] in expected}
    if any(not isinstance(title,str) or not title.strip() for title in choices.values()):
        raise ValueError("Invalid approved choice title")
    return expected,choices

def verify_generated(expected,sources):
    reconcile(expected,identities((source["id"] for source in sources),"generated house"),
              "Generator inventory drift")

def verify_candidate(expected,entries,reports,config):
    prefix="tmm:"
    for row in entries:
        if not row["id"].startswith(prefix): raise ValueError("Invalid converted house namespace")
    reconcile(expected,identities((row["id"][len(prefix):] for row in entries),"manifest house"),
              "Manifest inventory drift")
    reconcile(expected,identities((row["id"] for row in reports),"report house"),
              "Report inventory drift")
    files={row["file"] for row in entries}
    expected_files={key+".gz" for key in expected}
    reconcile(expected_files,files,"Manifest file inventory drift")
    for row in entries:
        if row["file"] != row["id"][len(prefix):]+".gz":
            raise ValueError("Manifest file identity mismatch: "+row["id"])
    reconcile(expected_files,{path.name for path in config.iterdir() if path.is_file()},
              "Written file inventory drift")
    for row in entries:
        if hashlib.sha256((config/row["file"]).read_bytes()).hexdigest()!=row["sha256"]:
            raise ValueError("Written file digest mismatch: "+row["id"])
    if sum(x["expanded_bytes"] for x in reports)>192*1024*1024:
        raise ValueError("Catalog expanded size limit exceeded")

def run(output):
    if output.exists(): raise FileExistsError(output)
    # Preserve source IDs, current approved generators and canonical choice titles.
    builder=load_builder()
    _,houses=builder.load_catalog()
    houses=list(houses)
    meta=read_json(Path(__file__).with_name("tmm-house-anchors.json"))
    expected,choices=approved_inventory(houses,meta,read_json(ROOT/"manifest/starter_home_choices.json")["choices"])
    with tempfile.TemporaryDirectory(prefix="tyr-prefab-convert-") as tmp:
        work=Path(tmp)/"donors"
        shutil.copytree(DONORS,work,ignore=shutil.ignore_patterns("prefab-extension","__pycache__","local-audit.json"))
        sources=list(builder.build_previews(houses,work))
        verify_generated(expected,sources)
        dest=Path(tmp)/"candidate"; config=dest/"config/tyr_prefab"; config.mkdir(parents=True)
        entries=[]; reports=[]
        for source in sources:
            key=source["id"]; anchor=meta[key]
            data,report=convert(source["_nbt_path"],choices[key],anchor["grade"],anchor["front"])
            if report["raw_nbt_sha256"]!=source["raw_sha256"]: raise ValueError("Input changed")
            filename=key+".gz"; (config/filename).write_bytes(data)
            entries.append(dict(id="tmm:"+key,name=choices[key],file=filename,
                sha256=report["native_sha256"],picture="prefab:textures/item/item_house.png",preserveOmitted=True))
            if key=="dwarven_foundry":
                policy=json.loads((work/"design/dwarven-foundry-v1/shaft-placement-policy.json").read_text())
                def relative(pos): return [x-y for x,y in zip(pos,report["anchor"])]
                entries[-1]["mineShaft"]=dict(hatch=relative(policy["hatch"]),
                    bottomLadder=relative(policy["templateBottomLadder"]),
                    ladderFacing=policy["ladderFacing"],includeChest=False)
            reports.append(dict(id=key,**report,anchor_evidence=anchor["evidence"]))
        verify_candidate(expected,entries,reports,config)
        (config/"houses.json").write_text(json.dumps(dict(schema=1,houses=entries),indent=2)+"\n")
        (dest/"conversion-report.json").write_text(json.dumps(dict(status="OFFLINE_CONVERSION_ONLY",houses=reports,
            note="Native blockstate/rotation, claims, grade/entrance, BE loading, shaft and game UI not accepted; generic thumbnail is placeholder."),indent=2)+"\n")
        # Donor licenses accompany converted candidate content.
        notices=dest/"licenses"; notices.mkdir()
        shutil.copyfile(DONORS/"design/hearthkeeper-v1/LICENSE.txt",notices/"hearthkeeper-MIT.txt")
        shutil.copyfile(DONORS/"design/arcane-forge-v1/LICENSE-MIMICRY",notices/"arcane-forge-MIT.txt")
        shutil.copytree(dest,output)
        print(json.dumps(dict(converted=len(entries),entries=sum(x["entries"] for x in reports),block_entities=sum(x["block_entities"] for x in reports),expanded_bytes=sum(x["expanded_bytes"] for x in reports)),indent=2))
if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("output",type=Path);run(p.parse_args().output)

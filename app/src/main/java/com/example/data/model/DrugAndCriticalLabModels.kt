package com.example.data.model

import androidx.compose.runtime.Immutable
import java.util.Locale
import kotlin.random.Random

enum class DrugStudioCategory(val label: String) {
    ALL("All"),
    ANTICOAGULANTS("Anticoagulants"),
    CARDIAC_VASOACTIVE("Cardiac & ICU"),
    TOXICOLOGY("Toxicology"),
    OBG_NEURO("OBG & Neuro"),
    ELECTROLYTES_METABOLIC("Electrolytes & Endo"),
    PSYCH_ANTIMICROBIAL("Psych & Abx")
}

enum class CriticalLabPanel(val label: String) {
    ALL("All Panels"),
    ELECTROLYTES("Electrolytes"),
    ABG_ACID_BASE("ABG & Acid-Base"),
    CARDIAC_COAG("Cardiac & Coag"),
    HEMATOLOGY("Hematology"),
    RENAL_HEPATIC("Renal & Hepatic"),
    MATERNAL_NEONATAL("Maternal & NICU")
}

@Immutable
data class HighAlertDrugEntry(
    val id: String,
    val drugName: String,
    val drugClass: String,
    val category: DrugStudioCategory,
    val therapeuticRange: String,
    val toxicitySigns: String,
    val specificAntidote: String,
    val antidoteDose: String,
    val nursingSafetyAlert: String,
    val examPearl: String
)

@Immutable
data class CriticalLabEntry(
    val id: String,
    val analyte: String,
    val unit: String,
    val panel: CriticalLabPanel,
    val normalRange: String,
    val criticalLow: String,
    val criticalHigh: String,
    val immediateBedsideAction: String,
    val clinicalHallmark: String
)

@Immutable
data class DrugLabQuizQuestion(
    val id: String,
    val badge: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val rationale: String
)

object DrugAndCriticalLabCatalog {

    val HIGH_ALERT_DRUGS: List<HighAlertDrugEntry> = listOf(
        // 1-5: Anticoagulants & Thrombolytics
        HighAlertDrugEntry(
            id = "drug_heparin",
            drugName = "Unfractionated Heparin (UFH)",
            drugClass = "Parenteral Anticoagulant",
            category = DrugStudioCategory.ANTICOAGULANTS,
            therapeuticRange = "aPTT 1.5–2.5× control (45–75 sec)",
            toxicitySigns = "Hematuria, melena, epistaxis, retroperitoneal bleed, >50% platelet drop (HIT)",
            specificAntidote = "Protamine Sulfate",
            antidoteDose = "1 mg IV per 100 units of residual heparin (slow IV <=50 mg/10 min)",
            nursingSafetyAlert = "Always infuse via smart pump with independent double-check; monitor baseline and serial platelets for HIT.",
            examPearl = "Safe in pregnancy (does not cross placenta). If HIT occurs, stop ALL heparin including line flushes and start Argatroban."
        ),
        HighAlertDrugEntry(
            id = "drug_warfarin",
            drugName = "Warfarin (Coumadin)",
            drugClass = "Vitamin K Antagonist (Oral)",
            category = DrugStudioCategory.ANTICOAGULANTS,
            therapeuticRange = "INR 2.0–3.0 (2.5–3.5 for mechanical mitral valve)",
            toxicitySigns = "Ecchymosis, gingival bleeding, hematuria, intracranial hemorrhage, INR >4.5",
            specificAntidote = "Vitamin K1 (Phytonadione) + 4-Factor PCC / FFP",
            antidoteDose = "Oral/IV Vitamin K 2.5–10 mg; 4F-PCC for life-threatening bleed",
            nursingSafetyAlert = "Teach consistent daily intake of green leafy vegetables (avoid sudden surges or total elimination); strictly contraindicated in pregnancy.",
            examPearl = "Onset takes 3–5 days (bridge with heparin initially); inhibits Factors II, VII, IX, X and Proteins C & S."
        ),
        HighAlertDrugEntry(
            id = "drug_dabigatran",
            drugName = "Dabigatran",
            drugClass = "Direct Thrombin Inhibitor (DOAC)",
            category = DrugStudioCategory.ANTICOAGULANTS,
            therapeuticRange = "Fixed oral dosing (monitor renal CrCl)",
            toxicitySigns = "GI hemorrhage, intracranial bleeding, prolonged thrombin time (TT)",
            specificAntidote = "Idarucizumab (Praxbind)",
            antidoteDose = "5 g IV total (two 2.5 g vials administered consecutively)",
            nursingSafetyAlert = "Do NOT open, crush, or chew capsules (increases bioavailability by 75% and spikes bleeding risk).",
            examPearl = "Idarucizumab is a monoclonal antibody fragment specifically reversing Dabigatran within minutes."
        ),
        HighAlertDrugEntry(
            id = "drug_fxa_doac",
            drugName = "Apixaban / Rivaroxaban",
            drugClass = "Direct Factor Xa Inhibitors (DOAC)",
            category = DrugStudioCategory.ANTICOAGULANTS,
            therapeuticRange = "Fixed oral dosing (no routine INR needed)",
            toxicitySigns = "Major mucosal, GI, or intracranial bleeding",
            specificAntidote = "Andexanet Alfa (or 4-Factor PCC)",
            antidoteDose = "IV bolus + 2-hour infusion based on last DOAC dose/timing",
            nursingSafetyAlert = "Assess renal function before prescribing; avoid concurrent NSAIDs or dual antiplatelets unless strictly ordered.",
            examPearl = "Rivaroxaban 15–20 mg doses must be taken with food to maximize absorption."
        ),
        HighAlertDrugEntry(
            id = "drug_alteplase",
            drugName = "Alteplase (tPA) / Tenecteplase",
            drugClass = "Fibrinolytic / Thrombolytic",
            category = DrugStudioCategory.ANTICOAGULANTS,
            therapeuticRange = "Stroke <=4.5 hr; STEMI if PCI >120 min",
            toxicitySigns = "Sudden headache, neuro decline (ICH), orolingual angioedema, severe GI bleed",
            specificAntidote = "Cryoprecipitate / Tranexamic Acid / Aminocaproic Acid",
            antidoteDose = "Stop infusion immediately; Cryoprecipitate 10 units + TXA 1 g IV",
            nursingSafetyAlert = "Keep BP <180/105 mmHg for 24 hr post-tPA; avoid IM injections, NG tubes, or Foley insertion during first 24 hr if possible.",
            examPearl = "Absolute contraindication: any prior ICH, active internal bleeding, INR >1.7, or platelets <100,000/mm³."
        ),

        // 6-12: Cardiac & ICU Vasoactive
        HighAlertDrugEntry(
            id = "drug_digoxin",
            drugName = "Digoxin",
            drugClass = "Cardiac Glycoside",
            category = DrugStudioCategory.CARDIAC_VASOACTIVE,
            therapeuticRange = "0.5–2.0 ng/mL (0.5–0.9 ng/mL ideal in HFrEF)",
            toxicitySigns = "Anorexia, nausea, xanthopsia (yellow-green halos), bradycardia, PVCs, AV block",
            specificAntidote = "Digoxin Immune Fab (Digibind)",
            antidoteDose = "Vial count based on serum digoxin × weight (kg) ÷ 100",
            nursingSafetyAlert = "Count full 1-minute APICAL pulse before every dose (hold if <60 bpm in adults, <70 child, <90 infant); monitor K+ closely.",
            examPearl = "Hypokalemia (loop/thiazide diuretics) and renal impairment strongly precipitate Digoxin toxicity."
        ),
        HighAlertDrugEntry(
            id = "drug_norepinephrine",
            drugName = "Norepinephrine (Noradrenaline)",
            drugClass = "Alpha-1 > Beta-1 Vasopressor",
            category = DrugStudioCategory.CARDIAC_VASOACTIVE,
            therapeuticRange = "Titrate 0.05–1.0 mcg/kg/min to MAP >=65 mmHg",
            toxicitySigns = "Peripheral extravasation necrosis, severe vasoconstriction, digital ischemia, reflex bradycardia",
            specificAntidote = "Phentolamine (local subcutaneous infiltration)",
            antidoteDose = "5–10 mg in 10–15 mL NS injected locally around blanched extravasation site",
            nursingSafetyAlert = "First-line vasopressor in septic shock; infuse via central venous line whenever possible and inspect peripheral IV q15min.",
            examPearl = "NEVER abruptly stop infusion (causes rebound shock); wean gradually once volume resuscitation restores MAP."
        ),
        HighAlertDrugEntry(
            id = "drug_amiodarone",
            drugName = "Amiodarone",
            drugClass = "Class III Antiarrhythmic",
            category = DrugStudioCategory.CARDIAC_VASOACTIVE,
            therapeuticRange = "ACLS: 300 mg IV bolus (arrest) or 150 mg/10 min (stable VT)",
            toxicitySigns = "Pulmonary fibrosis, hypo/hyperthyroidism, corneal microdeposits, blue-gray skin, QT prolongation, hepatotoxicity",
            specificAntidote = "Supportive + Magnesium Sulfate (if Torsades) / Temporary Pacing",
            antidoteDose = "Stop drug; IV MgSO4 2 g if polymorphic VT develops",
            nursingSafetyAlert = "Infuse IV maintenance >2 hr in glass/non-PVC bottles with an inline 0.22-micron filter; monitor baseline PFTs, LFTs, TSH.",
            examPearl = "Contains 37% iodine by weight—causes both Wolff-Chaikoff hypothyroidism and Jod-Basedow hyperthyroidism."
        ),
        HighAlertDrugEntry(
            id = "drug_nitroprusside",
            drugName = "Sodium Nitroprusside",
            drugClass = "Direct Arterial & Venous Vasodilator",
            category = DrugStudioCategory.CARDIAC_VASOACTIVE,
            therapeuticRange = "0.3–10 mcg/kg/min (continuous arterial line)",
            toxicitySigns = "Profound hypotension, unexplained lactic acidosis, confusion, tachyphylaxis (cyanide toxicity)",
            specificAntidote = "Hydroxocobalamin / Sodium Thiosulfate",
            antidoteDose = "Hydroxocobalamin 5 g IV over 15 min (or Sodium Thiosulfate 12.5 g IV)",
            nursingSafetyAlert = "Wrap IV bag and tubing in opaque foil to protect from light degradation; discard if solution turns dark blue/brown.",
            examPearl = "Prolonged (>48 hr) or high-rate (>2 mcg/kg/min) infusions release cyanide ions, especially in renal/hepatic failure."
        ),
        HighAlertDrugEntry(
            id = "drug_beta_blocker",
            drugName = "Beta-Blockers (Metoprolol / Propranolol)",
            drugClass = "Beta-Adrenergic Antagonist",
            category = DrugStudioCategory.CARDIAC_VASOACTIVE,
            therapeuticRange = "Target HR 55–70 bpm & SBP >90–100 mmHg",
            toxicitySigns = "Refractory bradycardia, cardiogenic shock, hypoglycemia masking, severe bronchospasm (non-selective)",
            specificAntidote = "IV Glucagon (plus High-Dose Insulin Euglycemia)",
            antidoteDose = "Glucagon 3–5 mg IV bolus followed by 2–5 mg/hr infusion",
            nursingSafetyAlert = "Hold and notify physician if HR <60 bpm or SBP <90 mmHg; avoid non-selective beta-blockers (Propranolol) in asthma/COPD.",
            examPearl = "Glucagon bypasses blocked beta-1 receptors to activate adenylate cyclase directly, increasing cAMP and heart contractility."
        ),
        HighAlertDrugEntry(
            id = "drug_ccb",
            drugName = "Calcium Channel Blockers (Verapamil / Amlodipine)",
            drugClass = "L-Type Calcium Channel Antagonist",
            category = DrugStudioCategory.CARDIAC_VASOACTIVE,
            therapeuticRange = "Titrated to BP & ventricular rate control",
            toxicitySigns = "Severe hypotension, junctional bradycardia/AV block, hyperglycemia (blocked pancreatic insulin release)",
            specificAntidote = "IV Calcium Chloride/Gluconate + High-Dose Insulin (HIE) + Lipid Emulsion",
            antidoteDose = "10% Calcium Chloride 1 g IV central (or 3 g Calcium Gluconate peripheral)",
            nursingSafetyAlert = "Avoid grapefruit juice (CYP3A4 inhibition increases toxicity); monitor PR interval and peripheral ankle edema.",
            examPearl = "Unlike beta-blocker overdose (hypoglycemia), CCB overdose classically causes HYPERGLYCEMIA due to inhibited pancreatic Ca2+ influx."
        ),
        HighAlertDrugEntry(
            id = "drug_lidocaine",
            drugName = "Lidocaine / Bupivacaine (Local Anesthetics)",
            drugClass = "Class IB Antiarrhythmic / Local Anesthetic",
            category = DrugStudioCategory.CARDIAC_VASOACTIVE,
            therapeuticRange = "Serum Lidocaine 1.5–5.0 mcg/mL",
            toxicitySigns = "Metallic taste, circumoral numbness, tinnitus, seizures, refractory cardiac arrest (LAST)",
            specificAntidote = "20% Intravenous Lipid Emulsion (Intralipid)",
            antidoteDose = "1.5 mL/kg IV bolus over 1 min followed by 0.25 mL/kg/min infusion",
            nursingSafetyAlert = "Aspirate before local anesthetic injection to prevent accidental intravascular administration; keep Lipid Emulsion in OT/Labor suites.",
            examPearl = "Tinnitus and metallic taste are classic earliest CNS warning signs of Local Anesthetic Systemic Toxicity (LAST)."
        ),

        // 13-21: Toxicology & Overdose Antidotes
        HighAlertDrugEntry(
            id = "drug_acetaminophen",
            drugName = "Acetaminophen (Paracetamol)",
            drugClass = "Non-Opioid Analgesic / Antipyretic",
            category = DrugStudioCategory.TOXICOLOGY,
            therapeuticRange = "Max adult dose 4 g/day (<=2–3 g/day in liver disease)",
            toxicitySigns = "Nausea/vomiting (0–24h), RUQ pain & rising AST/ALT (24–72h), fulminant hepatic failure (>72h)",
            specificAntidote = "N-Acetylcysteine (NAC)",
            antidoteDose = "IV 150 mg/kg over 1 hr -> 50 mg/kg over 4 hr -> 100 mg/kg over 16 hr",
            nursingSafetyAlert = "Draw 4-hour post-ingestion serum acetaminophen level to plot on the Rumack-Matthew nomogram; most effective if started within 8 hours.",
            examPearl = "NAC replenishes hepatic glutathione to neutralize the toxic CYP2E1 metabolite NAPQI."
        ),
        HighAlertDrugEntry(
            id = "drug_opioids",
            drugName = "Morphine / Fentanyl / Opioids",
            drugClass = "Mu-Opioid Receptor Agonist",
            category = DrugStudioCategory.TOXICOLOGY,
            therapeuticRange = "Titrated to pain score with RR >=12/min",
            toxicitySigns = "Classic triad: Respiratory depression (<10/min), pinpoint pupils (miosis), coma",
            specificAntidote = "Naloxone (Narcan)",
            antidoteDose = "0.4–2 mg IV/IM/IN q2–3 min titrated to adequate spontaneous ventilation",
            nursingSafetyAlert = "Naloxone half-life (30–60 min) is SHORTER than most opioids—monitor continuously for recurrent respiratory depression ('renarcotization').",
            examPearl = "Always pair chronic opioid therapy with a stimulant bowel regimen (senna/bisacodyl); tolerance NEVER develops to constipation."
        ),
        HighAlertDrugEntry(
            id = "drug_benzos",
            drugName = "Midazolam / Diazepam / Lorazepam",
            drugClass = "GABA-A Positive Allosteric Modulator",
            category = DrugStudioCategory.TOXICOLOGY,
            therapeuticRange = "Titrated to sedation / seizure termination",
            toxicitySigns = "Somnolence, slurred speech, ataxia, hypoventilation (especially with alcohol/opioids)",
            specificAntidote = "Flumazenil",
            antidoteDose = "0.2 mg IV over 15 sec; repeat 0.2 mg q1min (max 1–3 mg)",
            nursingSafetyAlert = "CONTRAINDICATED in chronic benzodiazepine dependence or co-ingestion of tricyclic antidepressants (precipitates intractable seizures).",
            examPearl = "LOT benzos (Lorazepam, Oxazepam, Temazepam) are safest in liver cirrhosis because they undergo pure glucuronidation."
        ),
        HighAlertDrugEntry(
            id = "drug_organophosphates",
            drugName = "Organophosphate Pesticides (Malathion / Parathion)",
            drugClass = "Irreversible Acetylcholinesterase Inhibitor",
            category = DrugStudioCategory.TOXICOLOGY,
            therapeuticRange = "Toxicological exposure (agricultural/accidental)",
            toxicitySigns = "DUMBELS/SLUDGE: bronchorrhea, pinpoint pupils, bradycardia, diaphoresis, fasciculations, garlic odor",
            specificAntidote = "Atropine Sulfate + Pralidoxime (2-PAM)",
            antidoteDose = "Atropine 2–5 mg IV q5–10min (double until lungs clear) + 2-PAM 1–2 g IV",
            nursingSafetyAlert = "Decontaminate skin/remove clothing FIRST using PPE to protect staff; titrate Atropine to DRY BRONCHIAL SECRETIONS, not pupil size.",
            examPearl = "Atropine reverses muscarinic effects; Pralidoxime regenerates AChE at nicotinic neuromuscular junctions before 'aging'."
        ),
        HighAlertDrugEntry(
            id = "drug_iron",
            drugName = "Ferrous Sulfate / Iron Salts Overdose",
            drugClass = "Heavy Metal / Hematinic",
            category = DrugStudioCategory.TOXICOLOGY,
            therapeuticRange = "Serum Iron 60–170 mcg/dL (toxic >350–500 mcg/dL)",
            toxicitySigns = "Hemorrhagic gastroenteritis, anion-gap metabolic acidosis, shock, hepatic necrosis, radiopaque pills on X-ray",
            specificAntidote = "Deferoxamine (Desferrioxamine)",
            antidoteDose = "15 mg/kg/hr continuous IV infusion",
            nursingSafetyAlert = "Activated charcoal does NOT bind iron; expect harmless 'vin rosé' (pink-orange) urine confirming iron chelation excretion.",
            examPearl = "Iron poisoning has 4 stages including a deceptive 'latent recovery' phase (6–24 hr) before abrupt shock and liver failure."
        ),
        HighAlertDrugEntry(
            id = "drug_carbon_monoxide",
            drugName = "Carbon Monoxide (Smoke Inhalation)",
            drugClass = "Cellular Asphyxiant Gas",
            category = DrugStudioCategory.TOXICOLOGY,
            therapeuticRange = "Carboxyhemoglobin <2% non-smokers (<5–9% smokers)",
            toxicitySigns = "Headache, confusion, syncope, cherry-red lips (late/rare), falsely normal SpO2 on standard oximeter",
            specificAntidote = "100% High-Flow Non-Rebreather O2 (or Hyperbaric Oxygen)",
            antidoteDose = "100% FiO2 cuts COHb half-life from ~5 hr to ~60–90 min (HBO ~23 min)",
            nursingSafetyAlert = "Standard pulse oximetry reads falsely ~98–100%; confirm diagnosis using ABG co-oximetry.",
            examPearl = "Indications for Hyperbaric O2: COHb >25% (>15% in pregnancy), loss of consciousness, cardiac ischemia, or severe acidosis."
        ),
        HighAlertDrugEntry(
            id = "drug_cyanide",
            drugName = "Cyanide (Smoke / Nitroprusside Toxicity)",
            drugClass = "Cytochrome c Oxidase Inhibitor",
            category = DrugStudioCategory.TOXICOLOGY,
            therapeuticRange = "Zero physiological tolerance",
            toxicitySigns = "Sudden collapse, severe lactic acidosis (>8–10 mmol/L), bitter almond breath, narrowed AV O2 difference",
            specificAntidote = "Hydroxocobalamin (Cyanokit)",
            antidoteDose = "5 g IV over 15 min (binds cyanide directly to form Vitamin B12)",
            nursingSafetyAlert = "Hydroxocobalamin turns skin, mucous membranes, and urine bright reddish-purple transiently (interferes with some colorimetric labs).",
            examPearl = "Cyanide blocks mitochondrial oxidative phosphorylation, causing venous blood to appear bright arterial-red."
        ),
        HighAlertDrugEntry(
            id = "drug_methemoglobin",
            drugName = "Benzocaine / Dapsone / Nitrates (Methemoglobinemia)",
            drugClass = "Hemoglobin Oxidizing Agents (Fe2+ -> Fe3+)",
            category = DrugStudioCategory.TOXICOLOGY,
            therapeuticRange = "Methemoglobin <1.5%",
            toxicitySigns = "Central cyanosis unresponsive to 100% O2, chocolate-brown blood, SpO2 fixed at ~85% despite high PaO2",
            specificAntidote = "Methylene Blue 1% IV (Vitamin C if severe G6PD deficiency)",
            antidoteDose = "1–2 mg/kg IV slowly over 5 minutes",
            nursingSafetyAlert = "Do NOT give Methylene Blue in severe G6PD deficiency (ineffective and triggers acute hemolytic crisis); use high-dose Ascorbic Acid.",
            examPearl = "Classic NORCET clue: 'Saturation Gap' (SpO2 stuck ~85% + PaO2 >200 mmHg + chocolate-brown blood)."
        ),
        HighAlertDrugEntry(
            id = "drug_methanol",
            drugName = "Methanol / Ethylene Glycol (Toxic Alcohols)",
            drugClass = "Toxic Industrial Alcohols",
            category = DrugStudioCategory.TOXICOLOGY,
            therapeuticRange = "High anion-gap metabolic acidosis + High osmolar gap",
            toxicitySigns = "Methanol: 'snowfield' blindness/optic neuritis; Ethylene glycol: acute renal failure + calcium oxalate crystals",
            specificAntidote = "Fomepizole (4-MP) or IV Ethanol + Hemodialysis",
            antidoteDose = "Fomepizole 15 mg/kg IV load, then 10 mg/kg q12h",
            nursingSafetyAlert = "Add Leucovorin/Folate for methanol and Thiamine/Pyridoxine for ethylene glycol to shunt toxic metabolites safely.",
            examPearl = "Fomepizole competitively inhibits Alcohol Dehydrogenase (ADH), preventing formation of formic acid or oxalic acid."
        ),

        // 22-24: OBG & Neuro
        HighAlertDrugEntry(
            id = "drug_mgso4",
            drugName = "Magnesium Sulfate (MgSO4)",
            drugClass = "Anticonvulsant (Preeclampsia/Eclampsia) & Neuroprotectant",
            category = DrugStudioCategory.OBG_NEURO,
            therapeuticRange = "4.8–8.4 mg/dL (4–7 mEq/L)",
            toxicitySigns = "Loss of patellar DTRs (EARLIEST sign, >8–10 mg/dL), RR <12/min, oliguria <30 mL/hr, cardiac arrest",
            specificAntidote = "10% Calcium Gluconate",
            antidoteDose = "1 g (10 mL of 10%) IV slowly over 3–5 minutes",
            nursingSafetyAlert = "Check 3 bedside gates BEFORE every maintenance dose: Patellar reflex PRESENT, RR >=12–16/min, Urine output >=30 mL/hr.",
            examPearl = "Pritchard regimen: 4 g IV slow + 10 g deep IM (5 g each buttock) loading, then 5 g IM q4h alternate buttocks."
        ),
        HighAlertDrugEntry(
            id = "drug_oxytocin",
            drugName = "Oxytocin (Pitocin)",
            drugClass = "Uterotonic Hormone",
            category = DrugStudioCategory.OBG_NEURO,
            therapeuticRange = "Titrated via pump for 3–5 contractions/10 min",
            toxicitySigns = "Uterine tachysystole (>5 contractions/10 min), fetal late decelerations, uterine rupture, water intoxication (ADH-like)",
            specificAntidote = "Stop Infusion Immediately + Terbutaline 0.25 mg SC (if tachysystole persists)",
            antidoteDose = "Discontinue Pitocin, left lateral position, O2, isotonic IV bolus",
            nursingSafetyAlert = "Always administer via secondary piggyback line connected to an infusion pump; NEVER give IV push during labor.",
            examPearl = "First-line AMTSL drug (10 IU IM within 1 min of birth) to prevent postpartum hemorrhage."
        ),
        HighAlertDrugEntry(
            id = "drug_phenytoin",
            drugName = "Phenytoin (Dilantin)",
            drugClass = "Hydantoin Antiepileptic",
            category = DrugStudioCategory.OBG_NEURO,
            therapeuticRange = "10–20 mcg/mL (free phenytoin 1–2 mcg/mL)",
            toxicitySigns = "Nystagmus, ataxia, slurred speech, purple glove syndrome (extravasation), gingival hyperplasia, SJS",
            specificAntidote = "Supportive + Activated Charcoal (oral) / Folic Acid prophylaxis",
            antidoteDose = "Stop infusion; monitor ECG and hypotension",
            nursingSafetyAlert = "Dilute IV Phenytoin EXCLUSIVELY in 0.9% Normal Saline (precipitates in Dextrose!) and infuse <=50 mg/min via inline filter.",
            examPearl = "Zero-order saturation kinetics mean small dose increases near upper therapeutic range can cause dramatic toxic spikes."
        ),

        // 25-27: Electrolytes & Metabolic
        HighAlertDrugEntry(
            id = "drug_kcl",
            drugName = "Concentrated Potassium Chloride (KCl)",
            drugClass = "High-Alert Electrolyte Replacement",
            category = DrugStudioCategory.ELECTROLYTES_METABOLIC,
            therapeuticRange = "Serum K+ 3.5–5.0 mEq/L",
            toxicitySigns = "Peaked tall T waves, widened QRS, sine-wave pattern, cardiac arrest (if infused too fast/IV push)",
            specificAntidote = "10% IV Calcium Gluconate (membrane) + Insulin/Dextrose (shift) + Dialysis",
            antidoteDose = "10% Calcium Gluconate 10 mL IV slow over 3 min first",
            nursingSafetyAlert = "NEVER give IV PUSH! Always dilute thoroughly, infuse via pump <=10 mEq/hr peripheral (<=20 mEq/hr central on telemetry), verify urine >=30 mL/hr.",
            examPearl = "Concentrated KCl vials must be removed from general ward stock per ISMP/NABH patient safety standards."
        ),
        HighAlertDrugEntry(
            id = "drug_insulin",
            drugName = "Regular Insulin / Rapid Analogs",
            drugClass = "Antidiabetic Hormone (High-Alert)",
            category = DrugStudioCategory.ELECTROLYTES_METABOLIC,
            therapeuticRange = "ICU glycemic target 140–180 mg/dL",
            toxicitySigns = "Hypoglycemia (<70 mg/dL: diaphoresis, tremor, confusion, seizures) and severe hypokalemia",
            specificAntidote = "IV 25%/50% Dextrose (or IM Glucagon 1 mg if no IV access)",
            antidoteDose = "D50W 25–50 mL IV push (or D25W 50–100 mL); 15 g oral carb if awake",
            nursingSafetyAlert = "ONLY Regular Insulin is given IV (e.g., DKA/hyperkalemia); check serum K+ BEFORE starting insulin in DKA (hold if K+ <3.3 mEq/L).",
            examPearl = "When mixing NPH + Regular in one syringe: 'Clear before Cloudy' (draw Regular first, then NPH). Never mix Glargine."
        ),
        HighAlertDrugEntry(
            id = "drug_hypertonic_saline",
            drugName = "3% Hypertonic Saline (NaCl)",
            drugClass = "Hyperosmolar Crystalloid",
            category = DrugStudioCategory.ELECTROLYTES_METABOLIC,
            therapeuticRange = "Serum Na+ 135–145 mEq/L (correct <=8–10 mEq/L per 24 hr)",
            toxicitySigns = "Osmotic Demyelination Syndrome (quadriparesis, dysarthria) if corrected too fast; pulmonary edema",
            specificAntidote = "DDAVP (Desmopressin) + D5W to re-lower overcorrected sodium",
            antidoteDose = "Stop 3% NaCl immediately if Na+ rises >8 mEq/L in 24 hr",
            nursingSafetyAlert = "Infuse via controlled smart pump in ICU/HDU with serum Na+ rechecked every 2–4 hours.",
            examPearl = "Used acutely for severe symptomatic hyponatremia (seizures/coma) and refractory raised ICP."
        ),

        // 28-30: Psych & Antimicrobials
        HighAlertDrugEntry(
            id = "drug_lithium",
            drugName = "Lithium Carbonate",
            drugClass = "Mood Stabilizer (Narrow Therapeutic Index)",
            category = DrugStudioCategory.PSYCH_ANTIMICROBIAL,
            therapeuticRange = "0.6–1.2 mEq/L (acute mania up to 1.5; toxic >1.5–2.0)",
            toxicitySigns = "Coarse tremors, severe diarrhea/vomiting, ataxia, slurred speech, seizures, renal/cardiac failure",
            specificAntidote = "0.9% Normal Saline Diuresis + Emergent Hemodialysis (>2.5 mEq/L)",
            antidoteDose = "No chemical chelator; restore Na+/volume and dialyze severe toxicity",
            nursingSafetyAlert = "Hyponatremia, dehydration, NSAIDs, ACEi, and thiazides precipitate toxicity; teach consistent sodium & 2.5–3 L fluid intake.",
            examPearl = "Fine hand tremor is a benign side effect; COARSE tremor + ataxia + GI upset indicate active Lithium toxicity."
        ),
        HighAlertDrugEntry(
            id = "drug_haloperidol",
            drugName = "Haloperidol / Antipsychotics",
            drugClass = "First-Generation Dopamine D2 Antagonist",
            category = DrugStudioCategory.PSYCH_ANTIMICROBIAL,
            therapeuticRange = "Oral/IM/IV titrated for acute psychosis/delirium",
            toxicitySigns = "NMS (fever >40°C, lead-pipe rigidity, high CK), acute dystonia (oculogyric crisis), QTc prolongation",
            specificAntidote = "Dantrolene / Bromocriptine (NMS) · Benztropine/Diphenhydramine (Dystonia)",
            antidoteDose = "Dantrolene 1–2.5 mg/kg IV for NMS; Benztropine 1–2 mg IM/IV for dystonia",
            nursingSafetyAlert = "Monitor baseline and serial QTc interval when giving IV Haloperidol; distinguish NMS (rigidity) from Serotonin Syndrome (clonus).",
            examPearl = "Tardive dyskinesia (involuntary lip-smacking/tongue protrusion) is assessed using the AIMS scale."
        ),
        HighAlertDrugEntry(
            id = "drug_vancomycin",
            drugName = "Vancomycin",
            drugClass = "Glycopeptide Antibiotic (MRSA)",
            category = DrugStudioCategory.PSYCH_ANTIMICROBIAL,
            therapeuticRange = "Trough 15–20 mcg/mL (severe MRSA) / AUC/MIC 400–600",
            toxicitySigns = "Red Man Syndrome (rate-related histamine flushing), nephrotoxicity, CN VIII ototoxicity",
            specificAntidote = "Pause Infusion + Diphenhydramine (for Red Man Syndrome)",
            antidoteDose = "Resume infusion slowly over >=60–120 minutes (<=10–15 mg/min)",
            nursingSafetyAlert = "Draw trough blood level 30 minutes BEFORE the 4th scheduled dose; monitor serum creatinine daily.",
            examPearl = "Oral Vancomycin is NOT absorbed systemically—it is used exclusively for severe Clostridioides difficile colitis."
        )
    )

    val CRITICAL_LAB_VALUES: List<CriticalLabEntry> = listOf(
        // 1-6: Electrolytes
        CriticalLabEntry(
            id = "lab_potassium",
            analyte = "Serum Potassium (K+)",
            unit = "mEq/L",
            panel = CriticalLabPanel.ELECTROLYTES,
            normalRange = "3.5 – 5.0",
            criticalLow = "< 2.5",
            criticalHigh = "> 6.0",
            immediateBedsideAction = "Place on continuous ECG monitor immediately. If K+ >6.0 with ECG changes, give IV 10% Calcium Gluconate first, then Insulin + Dextrose.",
            clinicalHallmark = "High K+: peaked T waves, wide QRS. Low K+: flat T waves, prominent U waves, ST depression."
        ),
        CriticalLabEntry(
            id = "lab_sodium",
            analyte = "Serum Sodium (Na+)",
            unit = "mEq/L",
            panel = CriticalLabPanel.ELECTROLYTES,
            normalRange = "135 – 145",
            criticalLow = "< 120",
            criticalHigh = "> 160",
            immediateBedsideAction = "Institute seizure precautions for Na+ <120; correct chronic hyponatremia <=8–10 mEq/L per 24 hr to prevent Osmotic Demyelination Syndrome.",
            clinicalHallmark = "Neurological priority: cerebral edema, confusion, and seizures in acute severe hyponatremia."
        ),
        CriticalLabEntry(
            id = "lab_calcium_total",
            analyte = "Total Serum Calcium (Ca2+)",
            unit = "mg/dL",
            panel = CriticalLabPanel.ELECTROLYTES,
            normalRange = "8.5 – 10.5",
            criticalLow = "< 6.5",
            criticalHigh = "> 13.0",
            immediateBedsideAction = "For <6.5 (tetany/stridor): IV 10% Calcium Gluconate slow push + airway tray at bedside. For >13.0: aggressive 0.9% NS hydration + calcitonin/bisphosphonate.",
            clinicalHallmark = "Low Ca2+: Trousseau & Chvostek signs, prolonged QT, laryngospasm. High Ca2+: 'stones, bones, groans, moans', short QT."
        ),
        CriticalLabEntry(
            id = "lab_calcium_ionized",
            analyte = "Ionized Calcium (iCa2+)",
            unit = "mmol/L",
            panel = CriticalLabPanel.ELECTROLYTES,
            normalRange = "1.15 – 1.32",
            criticalLow = "< 0.80",
            criticalHigh = "> 1.60",
            immediateBedsideAction = "Replace IV calcium during massive PRBC transfusion (citrate chelates ionized calcium) to restore cardiac contractility and clotting.",
            clinicalHallmark = "Biologically active calcium fraction unaffected by hypoalbuminemia; falls in respiratory alkalosis."
        ),
        CriticalLabEntry(
            id = "lab_magnesium",
            analyte = "Serum Magnesium (Mg2+)",
            unit = "mg/dL",
            panel = CriticalLabPanel.ELECTROLYTES,
            normalRange = "1.7 – 2.2",
            criticalLow = "< 1.0",
            criticalHigh = "> 4.5 (Toxic >8.5)",
            immediateBedsideAction = "Low Mg2+: replace IV MgSO4 (refractory hypokalemia will not correct until Mg2+ is repleted). High Mg2+: stop Mg infusion, give 10% Calcium Gluconate.",
            clinicalHallmark = "Low Mg2+: hyperreflexia, Torsades de Pointes. High Mg2+: absent patellar DTRs, respiratory depression."
        ),
        CriticalLabEntry(
            id = "lab_phosphate",
            analyte = "Serum Phosphorus (PO4)",
            unit = "mg/dL",
            panel = CriticalLabPanel.ELECTROLYTES,
            normalRange = "2.5 – 4.5",
            criticalLow = "< 1.0",
            criticalHigh = "> 9.0",
            immediateBedsideAction = "Monitor closely for respiratory muscle weakness and rhabdomyolysis in refeeding syndrome or DKA recovery when PO4 <1.0.",
            clinicalHallmark = "Inverse relationship with serum Calcium; classic hallmark deficiency of Refeeding Syndrome."
        ),

        // 7-12: ABG & Acid-Base
        CriticalLabEntry(
            id = "lab_abg_ph",
            analyte = "Arterial Blood pH",
            unit = "pH units",
            panel = CriticalLabPanel.ABG_ACID_BASE,
            normalRange = "7.35 – 7.45",
            criticalLow = "< 7.20",
            criticalHigh = "> 7.60",
            immediateBedsideAction = "Assess airway, ventilation, and perfusion immediately; prepare for intubation if severe uncompensated respiratory acidosis or shock.",
            clinicalHallmark = "Severe acidemia (<7.20) blunts catecholamine response and precipitates ventricular arrhythmias."
        ),
        CriticalLabEntry(
            id = "lab_abg_paco2",
            analyte = "Arterial PaCO2",
            unit = "mmHg",
            panel = CriticalLabPanel.ABG_ACID_BASE,
            normalRange = "35 – 45",
            criticalLow = "< 20",
            criticalHigh = "> 65 (Acute)",
            immediateBedsideAction = "Evaluate mental status (CO2 narcosis), prepare BiPAP/NIV or mechanical ventilation for acute hypercapnic respiratory failure.",
            clinicalHallmark = "PaCO2 >60 with drowsiness signals acute ventilatory failure; target SpO2 88–92% in chronic COPD retainers."
        ),
        CriticalLabEntry(
            id = "lab_abg_pao2",
            analyte = "Arterial PaO2",
            unit = "mmHg",
            panel = CriticalLabPanel.ABG_ACID_BASE,
            normalRange = "80 – 100",
            criticalLow = "< 55 (SpO2 <88%)",
            criticalHigh = "N/A",
            immediateBedsideAction = "Apply high-flow oxygen, position upright/prone if ARDS, check chest exam & CXR, and escalate respiratory support immediately.",
            clinicalHallmark = "PaO2/FiO2 ratio <=300 defines ARDS (<100 = severe ARDS)."
        ),
        CriticalLabEntry(
            id = "lab_abg_hco3",
            analyte = "Serum Bicarbonate (HCO3-)",
            unit = "mEq/L",
            panel = CriticalLabPanel.ABG_ACID_BASE,
            normalRange = "22 – 26",
            criticalLow = "< 10",
            criticalHigh = "> 40",
            immediateBedsideAction = "Calculate Anion Gap immediately for HCO3- <15 to identify DKA, lactic acidosis, renal failure, or toxic ingestion.",
            clinicalHallmark = "Kussmaul deep rapid breathing is the classic respiratory compensation for severe metabolic acidosis."
        ),
        CriticalLabEntry(
            id = "lab_lactate",
            analyte = "Arterial / Venous Lactate",
            unit = "mmol/L",
            panel = CriticalLabPanel.ABG_ACID_BASE,
            normalRange = "0.5 – 2.0",
            criticalLow = "N/A",
            criticalHigh = "> 4.0",
            immediateBedsideAction = "Trigger Sepsis Hour-1 Bundle immediately: blood cultures, broad-spectrum IV antibiotics, 30 mL/kg crystalloid bolus, repeat lactate in 2–4 hr.",
            clinicalHallmark = "Lactate >=4.0 mmol/L signifies severe tissue hypoperfusion and high mortality even if BP appears borderline."
        ),
        CriticalLabEntry(
            id = "lab_anion_gap",
            analyte = "Serum Anion Gap (Na − [Cl + HCO3])",
            unit = "mEq/L",
            panel = CriticalLabPanel.ABG_ACID_BASE,
            normalRange = "8 – 12",
            criticalLow = "N/A",
            criticalHigh = "> 20",
            immediateBedsideAction = "Screen MUDPILES causes (DKA, lactic acidosis, uremia, salicylates, methanol/ethylene glycol) and check ketones + lactate.",
            clinicalHallmark = "Closing the Anion Gap (<=12) + pH >7.30 + HCO3- >=15 signals DKA resolution."
        ),

        // 13-18: Cardiac & Coagulation
        CriticalLabEntry(
            id = "lab_troponin",
            analyte = "Cardiac Troponin I (cTnI)",
            unit = "ng/mL",
            panel = CriticalLabPanel.CARDIAC_COAG,
            normalRange = "< 0.04",
            criticalLow = "N/A",
            criticalHigh = "> 0.40 (or rising delta)",
            immediateBedsideAction = "Obtain 12-lead ECG within 10 minutes, place on telemetry, administer aspirin/ACS protocol, and activate cardiology/cath lab.",
            clinicalHallmark = "Gold-standard myocardial necrosis marker: rises 2–4 hr, peaks 12–24 hr, stays elevated 7–14 days."
        ),
        CriticalLabEntry(
            id = "lab_bnp",
            analyte = "B-Type Natriuretic Peptide (BNP)",
            unit = "pg/mL",
            panel = CriticalLabPanel.CARDIAC_COAG,
            normalRange = "< 100",
            criticalLow = "N/A",
            criticalHigh = "> 400 (Severe >900)",
            immediateBedsideAction = "Elevate HOB, monitor SpO2/crackles, administer IV loop diuretics/vasodilators per orders, track strict hourly I&O.",
            clinicalHallmark = "Distinguishes cardiogenic pulmonary edema/heart failure from COPD/asthma dyspnea."
        ),
        CriticalLabEntry(
            id = "lab_inr",
            analyte = "PT / INR",
            unit = "ratio",
            panel = CriticalLabPanel.CARDIAC_COAG,
            normalRange = "0.8 – 1.2 (2–3 Warfarin)",
            criticalLow = "N/A",
            criticalHigh = "> 5.0",
            immediateBedsideAction = "Hold Warfarin immediately, inspect for occult/frank bleeding, notify provider for Vitamin K1 (and 4F-PCC if actively bleeding).",
            clinicalHallmark = "Measures extrinsic pathway (Factor VII); prolonged by Warfarin, Vitamin K deficiency, liver failure, DIC."
        ),
        CriticalLabEntry(
            id = "lab_aptt",
            analyte = "Activated Partial Thromboplastin Time (aPTT)",
            unit = "sec",
            panel = CriticalLabPanel.CARDIAC_COAG,
            normalRange = "25 – 35 (45–75 Heparin)",
            criticalLow = "N/A",
            criticalHigh = "> 100",
            immediateBedsideAction = "Pause IV Heparin infusion immediately per nomogram, check for hematuria/bleeding, and have Protamine Sulfate available.",
            clinicalHallmark = "Measures intrinsic pathway (Factors VIII, IX, XI, XII); monitors Unfractionated Heparin."
        ),
        CriticalLabEntry(
            id = "lab_ddimer",
            analyte = "D-Dimer",
            unit = "ng/mL FEU",
            panel = CriticalLabPanel.CARDIAC_COAG,
            normalRange = "< 500",
            criticalLow = "N/A",
            criticalHigh = "> 2,000 (Acute VTE/DIC)",
            immediateBedsideAction = "Assess for dyspnea/pleuritic pain (PE), unilateral calf swelling (DVT), or generalized oozing (DIC); expedite CTPA/Doppler.",
            clinicalHallmark = "High sensitivity / high negative predictive value—a normal D-dimer safely rules out PE/DVT in low-risk patients."
        ),
        CriticalLabEntry(
            id = "lab_fibrinogen",
            analyte = "Serum Fibrinogen",
            unit = "mg/dL",
            panel = CriticalLabPanel.CARDIAC_COAG,
            normalRange = "200 – 400",
            criticalLow = "< 100 (<200 in PPH)",
            criticalHigh = "N/A",
            immediateBedsideAction = "Prepare Cryoprecipitate or Fibrinogen concentrate immediately in DIC or massive obstetric hemorrhage (PPH).",
            clinicalHallmark = "In postpartum hemorrhage, Fibrinogen <200 mg/dL is the strongest predictor of progression to severe life-threatening bleed."
        ),

        // 19-22: Hematology
        CriticalLabEntry(
            id = "lab_hemoglobin",
            analyte = "Hemoglobin (Hb)",
            unit = "g/dL",
            panel = CriticalLabPanel.HEMATOLOGY,
            normalRange = "M: 13.5–17.5 · F: 12–15.5",
            criticalLow = "< 7.0",
            criticalHigh = "> 20.0",
            immediateBedsideAction = "Verify active bleeding, type & cross-match PRBCs (restrictive threshold <7 g/dL; <8 g/dL in ACS), apply O2 if symptomatic.",
            clinicalHallmark = "1 unit of PRBCs typically raises adult Hemoglobin by ~1 g/dL and Hematocrit by ~3%."
        ),
        CriticalLabEntry(
            id = "lab_platelets",
            analyte = "Platelet Count",
            unit = "×10³/µL",
            panel = CriticalLabPanel.HEMATOLOGY,
            normalRange = "150 – 450",
            criticalLow = "< 20 (<50 if bleeding)",
            criticalHigh = "> 1,000",
            immediateBedsideAction = "Institute strict bleeding precautions (no IM injections, soft toothbrush, electric razor, stool softeners); prepare platelet transfusion if <10k or bleeding.",
            clinicalHallmark = "Spontaneous intracranial/mucosal hemorrhage risk rises sharply below 10,000–20,000/µL."
        ),
        CriticalLabEntry(
            id = "lab_wbc",
            analyte = "White Blood Cell (WBC) Count",
            unit = "×10³/µL",
            panel = CriticalLabPanel.HEMATOLOGY,
            normalRange = "4.0 – 11.0",
            criticalLow = "< 2.0",
            criticalHigh = "> 30.0",
            immediateBedsideAction = "Calculate Absolute Neutrophil Count (ANC) for low WBC; evaluate for sepsis or leukostasis (acute leukemia) if WBC >50–100k.",
            clinicalHallmark = "Both severe leukocytosis (>12k) and leukopenia (<4k) are classic SIRS/Sepsis warning criteria."
        ),
        CriticalLabEntry(
            id = "lab_anc",
            analyte = "Absolute Neutrophil Count (ANC)",
            unit = "cells/mm³",
            panel = CriticalLabPanel.HEMATOLOGY,
            normalRange = "1,500 – 8,000",
            criticalLow = "< 500 (Severe)",
            criticalHigh = "N/A",
            immediateBedsideAction = "Strict neutropenic precautions (no fresh flowers/raw salads, no rectal temps/enemas). If Temp >=38.3°C, draw cultures & give IV antipseudomonal antibiotic within 60 min!",
            clinicalHallmark = "Febrile neutropenia (ANC <500 + fever) is a medical emergency—never delay first IV antibiotic dose."
        ),

        // 23-31: Renal, Hepatic & Metabolic
        CriticalLabEntry(
            id = "lab_creatinine",
            analyte = "Serum Creatinine",
            unit = "mg/dL",
            panel = CriticalLabPanel.RENAL_HEPATIC,
            normalRange = "0.6 – 1.2",
            criticalLow = "N/A",
            criticalHigh = "> 4.0 (or acute +0.3)",
            immediateBedsideAction = "Hold nephrotoxins (NSAIDs, aminoglycosides, IV contrast, Metformin), monitor strict hourly urine output (<0.5 mL/kg/hr = AKI), check K+.",
            clinicalHallmark = "KDIGO AKI Stage 1: Creatinine rise >=0.3 mg/dL within 48 hr OR >=1.5× baseline OR urine <0.5 mL/kg/hr for 6 hr."
        ),
        CriticalLabEntry(
            id = "lab_bun",
            analyte = "Blood Urea Nitrogen (BUN)",
            unit = "mg/dL",
            panel = CriticalLabPanel.RENAL_HEPATIC,
            normalRange = "7 – 20",
            criticalLow = "N/A",
            criticalHigh = "> 100",
            immediateBedsideAction = "Assess for uremic encephalopathy (asterixis, confusion), pericardial friction rub (uremic pericarditis), and prepare for urgent dialysis.",
            clinicalHallmark = "BUN:Creatinine ratio >20:1 indicates prerenal azotemia (dehydration) or upper GI bleed."
        ),
        CriticalLabEntry(
            id = "lab_bilirubin_adult",
            analyte = "Total Bilirubin (Adult)",
            unit = "mg/dL",
            panel = CriticalLabPanel.RENAL_HEPATIC,
            normalRange = "0.3 – 1.2",
            criticalLow = "N/A",
            criticalHigh = "> 12.0",
            immediateBedsideAction = "Monitor INR, mental status (hepatic encephalopathy), and Charcot's triad/Reynolds' pentad (ascending cholangitis).",
            clinicalHallmark = "Clinical scleral icterus becomes visible when total serum bilirubin exceeds ~2.5–3.0 mg/dL."
        ),
        CriticalLabEntry(
            id = "lab_ammonia",
            analyte = "Serum Ammonia (NH3)",
            unit = "mcg/dL",
            panel = CriticalLabPanel.RENAL_HEPATIC,
            normalRange = "15 – 45",
            criticalLow = "N/A",
            criticalHigh = "> 100",
            immediateBedsideAction = "Assess for asterixis/confusion, protect airway if Grade III–IV encephalopathy, administer Lactulose (target 2–3 soft stools/day) + Rifaximin.",
            clinicalHallmark = "Send ammonia blood specimen on ICE immediately to avoid falsely elevated lab results."
        ),
        CriticalLabEntry(
            id = "lab_alt_ast",
            analyte = "Liver Transaminases (ALT / AST)",
            unit = "U/L",
            panel = CriticalLabPanel.RENAL_HEPATIC,
            normalRange = "7 – 40",
            criticalLow = "N/A",
            criticalHigh = "> 1,000 (Acute Necrosis)",
            immediateBedsideAction = "Hold all hepatotoxic medications (paracetamol, ATT: H/R/Z, statins), evaluate INR/glucose for acute liver failure.",
            clinicalHallmark = "AST:ALT ratio >2:1 suggests alcoholic liver disease; >1,000 U/L signals ischemic shock liver, viral hepatitis, or paracetamol toxicity."
        ),
        CriticalLabEntry(
            id = "lab_lipase",
            analyte = "Serum Lipase",
            unit = "U/L",
            panel = CriticalLabPanel.RENAL_HEPATIC,
            normalRange = "10 – 140",
            criticalLow = "N/A",
            criticalHigh = "> 420 (>3× ULN)",
            immediateBedsideAction = "Make patient NPO, initiate aggressive Ringer's Lactate resuscitation, give IV analgesia, and monitor serum calcium & SpO2.",
            clinicalHallmark = "Lipase is more specific and stays elevated longer than Amylase for diagnosing acute pancreatitis."
        ),
        CriticalLabEntry(
            id = "lab_glucose",
            analyte = "Blood Glucose (Random)",
            unit = "mg/dL",
            panel = CriticalLabPanel.RENAL_HEPATIC,
            normalRange = "70 – 140",
            criticalLow = "< 50 (Hypo <70)",
            criticalHigh = "> 400 (DKA/HHS)",
            immediateBedsideAction = "If <50 and unconscious: IV D50W 25–50 mL stat (recheck in 15 min). If >400: check ABG, ketones, and K+ before starting IV saline + Regular Insulin.",
            clinicalHallmark = "Rule of 15 for conscious hypoglycemia (<70): give 15 g fast carbs, wait 15 min, recheck capillary glucose."
        ),
        CriticalLabEntry(
            id = "lab_hba1c",
            analyte = "Glycated Hemoglobin (HbA1c)",
            unit = "%",
            panel = CriticalLabPanel.RENAL_HEPATIC,
            normalRange = "< 5.7 (DM >=6.5)",
            criticalLow = "N/A",
            criticalHigh = "> 10.0 (Severe Uncontrolled)",
            immediateBedsideAction = "Screen for microvascular complications (neuropathy, nephropathy, retinopathy) and intensify basal-bolus insulin/dietary education.",
            clinicalHallmark = "Reflects mean glycemic exposure over the preceding 2–3 months (120-day RBC lifespan)."
        ),
        CriticalLabEntry(
            id = "lab_lithium",
            analyte = "Serum Lithium",
            unit = "mEq/L",
            panel = CriticalLabPanel.RENAL_HEPATIC,
            normalRange = "0.6 – 1.2",
            criticalLow = "N/A",
            criticalHigh = "> 1.5 (Severe >2.5)",
            immediateBedsideAction = "Hold all Lithium doses immediately, check serum Na+ & creatinine, start IV 0.9% NS hydration, and notify nephrology if >2.5 or neurotoxic.",
            clinicalHallmark = "Draw Lithium trough level 12 hours after the last evening dose."
        ),

        // 32-36: Maternal & Neonatal
        CriticalLabEntry(
            id = "lab_neonatal_bili",
            analyte = "Neonatal Total Bilirubin (Term)",
            unit = "mg/dL",
            panel = CriticalLabPanel.MATERNAL_NEONATAL,
            normalRange = "< 12 (Day 3–5)",
            criticalLow = "N/A",
            criticalHigh = "> 20 (or any jaundice <24h)",
            immediateBedsideAction = "Initiate intensive phototherapy (eye shields + gonad cover + hydration) immediately; prepare for double-volume exchange transfusion if near kernicterus zone.",
            clinicalHallmark = "Unconjugated bilirubin crosses the neonatal blood-brain barrier causing irreversible Kernicterus (opisthotonos, high-pitched cry)."
        ),
        CriticalLabEntry(
            id = "lab_neonatal_glucose",
            analyte = "Neonatal Blood Glucose",
            unit = "mg/dL",
            panel = CriticalLabPanel.MATERNAL_NEONATAL,
            normalRange = "45 – 110",
            criticalLow = "< 40 (<25 severe)",
            criticalHigh = "> 200",
            immediateBedsideAction = "If symptomatic (jittery, apnea, seizures) or <25: give 10% Dextrose (D10W) 2 mL/kg IV bolus immediately, then GIR 6–8 mg/kg/min infusion.",
            clinicalHallmark = "Infants of diabetic mothers (IDM), LGA, SGA, and preterm neonates require early blood glucose screening within 1–2 hr of birth."
        ),
        CriticalLabEntry(
            id = "lab_hellp_platelets",
            analyte = "Maternal Platelets (Preeclampsia / HELLP)",
            unit = "×10³/µL",
            panel = CriticalLabPanel.MATERNAL_NEONATAL,
            normalRange = "150 – 450",
            criticalLow = "< 100 (<50 critical)",
            criticalHigh = "N/A",
            immediateBedsideAction = "Evaluate AST/ALT & LDH for HELLP syndrome, start MgSO4 seizure prophylaxis, control BP <160/110, avoid epidural if <70–80k, expedite delivery.",
            clinicalHallmark = "HELLP diagnostic triad: Hemolysis (schistocytes/high LDH), Elevated Liver enzymes (>2× ULN), Low Platelets (<100,000)."
        ),
        CriticalLabEntry(
            id = "lab_maternal_mg",
            analyte = "Maternal Serum Magnesium (on MgSO4)",
            unit = "mg/dL",
            panel = CriticalLabPanel.MATERNAL_NEONATAL,
            normalRange = "4.8 – 8.4 (Therapeutic)",
            criticalLow = "< 4.0 (Subtherapeutic)",
            criticalHigh = "> 9.6 (Toxic)",
            immediateBedsideAction = "Stop MgSO4 infusion immediately if DTRs vanish or RR <12/min; administer 10% Calcium Gluconate 1 g IV slowly over 3–5 minutes.",
            clinicalHallmark = "Toxicity progression: 9–12 loss of DTRs -> 12–15 respiratory paralysis -> >15–20 cardiac arrest."
        ),
        CriticalLabEntry(
            id = "lab_umbilical_ph",
            analyte = "Umbilical Cord Arterial pH",
            unit = "pH units",
            panel = CriticalLabPanel.MATERNAL_NEONATAL,
            normalRange = "7.20 – 7.38",
            criticalLow = "< 7.00 (Base Deficit >=12)",
            criticalHigh = "N/A",
            immediateBedsideAction = "Prepare full NRP neonatal resuscitation team and evaluate for therapeutic hypothermia (cooling within 6 hours) for HIE.",
            clinicalHallmark = "Cord arterial pH <7.00 with base deficit >=12 mmol/L defines severe acute intrapartum fetal metabolic acidemia."
        )
    )

    fun filterDrugs(query: String, category: DrugStudioCategory): List<HighAlertDrugEntry> {
        val q = query.trim().lowercase(Locale.ROOT)
        return HIGH_ALERT_DRUGS.filter { drug ->
            (category == DrugStudioCategory.ALL || drug.category == category) &&
                (q.isEmpty() ||
                    drug.drugName.lowercase(Locale.ROOT).contains(q) ||
                    drug.drugClass.lowercase(Locale.ROOT).contains(q) ||
                    drug.specificAntidote.lowercase(Locale.ROOT).contains(q) ||
                    drug.toxicitySigns.lowercase(Locale.ROOT).contains(q) ||
                    drug.examPearl.lowercase(Locale.ROOT).contains(q))
        }
    }

    fun filterLabs(query: String, panel: CriticalLabPanel): List<CriticalLabEntry> {
        val q = query.trim().lowercase(Locale.ROOT)
        return CRITICAL_LAB_VALUES.filter { lab ->
            (panel == CriticalLabPanel.ALL || lab.panel == panel) &&
                (q.isEmpty() ||
                    lab.analyte.lowercase(Locale.ROOT).contains(q) ||
                    lab.normalRange.lowercase(Locale.ROOT).contains(q) ||
                    lab.criticalLow.lowercase(Locale.ROOT).contains(q) ||
                    lab.criticalHigh.lowercase(Locale.ROOT).contains(q) ||
                    lab.clinicalHallmark.lowercase(Locale.ROOT).contains(q))
        }
    }

    /**
     * Dynamically constructs a varied rapid-fire quiz mixing Antidote matching,
     * Therapeutic Range recall, and Critical Panic Lab recognition.
     */
    fun generateRapidFireQuiz(count: Int = 10, seed: Long = System.currentTimeMillis()): List<DrugLabQuizQuestion> {
        val rng = Random(seed)
        val pool = mutableListOf<DrugLabQuizQuestion>()

        // 1. Antidote Matching Questions from HIGH_ALERT_DRUGS
        val uniqueAntidoteDrugs = HIGH_ALERT_DRUGS.distinctBy { it.specificAntidote }
        uniqueAntidoteDrugs.forEach { target ->
            val distractors = uniqueAntidoteDrugs
                .filter { it.id != target.id && it.specificAntidote != target.specificAntidote }
                .shuffled(rng)
                .take(3)
                .map { it.specificAntidote }
            if (distractors.size == 3) {
                val options = (distractors + target.specificAntidote).shuffled(rng)
                val correctIdx = options.indexOf(target.specificAntidote)
                pool.add(
                    DrugLabQuizQuestion(
                        id = "quiz_antidote_${target.id}",
                        badge = "ANTIDOTE",
                        prompt = "What is the specific antidote / reversal intervention for ${target.drugName} toxicity?",
                        options = options,
                        correctIndex = correctIdx,
                        rationale = "${target.specificAntidote} (${target.antidoteDose}). ${target.examPearl}"
                    )
                )
            }
        }

        // 2. Therapeutic Range Questions from drugs with concrete lab ranges
        val rangeDrugs = HIGH_ALERT_DRUGS.filter {
            it.id in setOf("drug_heparin", "drug_warfarin", "drug_digoxin", "drug_mgso4", "drug_phenytoin", "drug_lithium", "drug_vancomycin", "drug_kcl")
        }
        rangeDrugs.forEach { target ->
            val distractors = rangeDrugs
                .filter { it.id != target.id && it.therapeuticRange != target.therapeuticRange }
                .shuffled(rng)
                .take(3)
                .map { it.therapeuticRange }
            if (distractors.size == 3) {
                val options = (distractors + target.therapeuticRange).shuffled(rng)
                val correctIdx = options.indexOf(target.therapeuticRange)
                pool.add(
                    DrugLabQuizQuestion(
                        id = "quiz_range_${target.id}",
                        badge = "THERAPEUTIC RANGE",
                        prompt = "Which target therapeutic monitoring range applies to ${target.drugName}?",
                        options = options,
                        correctIndex = correctIdx,
                        rationale = "${target.drugName}: ${target.therapeuticRange}. Alert: ${target.nursingSafetyAlert}"
                    )
                )
            }
        }

        // 3. Critical Panic Lab Questions from CRITICAL_LAB_VALUES
        val panicLabs = CRITICAL_LAB_VALUES.filter { it.criticalLow != "N/A" || it.criticalHigh != "N/A" }
        panicLabs.forEach { target ->
            val correctAnswer = "${target.analyte} (${target.unit})"
            val distractors = panicLabs
                .filter { it.id != target.id }
                .shuffled(rng)
                .take(3)
                .map { "${it.analyte} (${it.unit})" }
            if (distractors.size == 3) {
                val options = (distractors + correctAnswer).shuffled(rng)
                val correctIdx = options.indexOf(correctAnswer)
                val thresholdText = buildString {
                    if (target.criticalLow != "N/A") append("Low ${target.criticalLow}")
                    if (target.criticalLow != "N/A" && target.criticalHigh != "N/A") append(" / ")
                    if (target.criticalHigh != "N/A") append("High ${target.criticalHigh}")
                }
                pool.add(
                    DrugLabQuizQuestion(
                        id = "quiz_lab_${target.id}",
                        badge = "PANIC LAB",
                        prompt = "A patient lab alert flags [$thresholdText ${target.unit}] (Normal: ${target.normalRange}) — hallmark: ${target.clinicalHallmark} Which analyte is this?",
                        options = options,
                        correctIndex = correctIdx,
                        rationale = "${target.analyte} (Normal ${target.normalRange} ${target.unit}; Critical $thresholdText). Bedside action: ${target.immediateBedsideAction}"
                    )
                )
            }
        }

        return pool.shuffled(rng).take(count.coerceIn(1, pool.size))
    }
}

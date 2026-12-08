"""Builds docs/uml/DoctorPointera.mdj (StarUML 7) from the Doctor Pointera code base.

Only model elements and top-level views are written; StarUML rebuilds compartments and labels itself.
"""
import json
import sys

_n = 0


def nid():
    global _n
    _n += 1
    return f"DP{_n:05d}"


def ref(o):
    return {"$ref": o["_id"]}


def el(type_, parent, **kw):
    o = {"_type": type_, "_id": nid(), "_parent": ref(parent)}
    o.update(kw)
    if parent is not None and "ownedElements" in parent and type_ not in NOT_OWNED:
        parent["ownedElements"].append(o)
    return o


NOT_OWNED = {"UMLAttribute", "UMLOperation", "UMLEnumerationLiteral", "UMLAssociationEnd",
             "UMLParameter", "UMLRegion", "UMLPseudostate", "UMLState", "UMLFinalState",
             "UMLTransition", "UMLLifeline", "UMLMessage", "UMLCombinedFragment",
             "UMLInteractionOperand", "UMLEvent"}


def container(type_, parent, name, **kw):
    o = el(type_, parent, name=name, ownedElements=[], **kw)
    return o


def diagram(type_, parent, name):
    d = el(type_, parent, name=name, ownedViews=[])
    return d


def view(type_, d, model=None, **kw):
    v = {"_type": type_, "_id": nid(), "_parent": ref(d)}
    if model is not None:
        v["model"] = ref(model)
    v.update(kw)
    d["ownedViews"].append(v)
    return v


def node(type_, d, model, x, y, w, h, **kw):
    return view(type_, d, model, left=x, top=y, width=w, height=h, **kw)


def center(v):
    return v["left"] + v["width"] / 2, v["top"] + v["height"] / 2


def edge(type_, d, model, tail, head, **kw):
    if "points" not in kw and "left" in tail and "left" in head:
        (x1, y1), (x2, y2) = center(tail), center(head)
        kw["points"] = f"{x1:.0f}:{y1:.0f};{x2:.0f}:{y2:.0f}"
    return view(type_, d, model, tail=ref(tail), head=ref(head), lineStyle=kw.pop("lineStyle", 1), **kw)


project = {"_type": "Project", "_id": nid(), "name": "Doctor Pointera", "ownedElements": []}
root = {"_type": "UMLModel", "_id": nid(), "_parent": ref(project), "name": "Doctor Pointera",
        "ownedElements": []}
project["ownedElements"].append(root)

# ---------------------------------------------------------------- 1. Use cases (course rules: uml-conception)
ucp = container("UMLPackage", root, "Use Case Model")
visitor = container("UMLActor", ucp, "Visitor")
user_a = container("UMLActor", ucp, "User")
patient = container("UMLActor", ucp, "Patient")
doctor = container("UMLActor", ucp, "Doctor")
gemini = container("UMLPackage", ucp, "Gemini API", stereotype="actor")   # secondary actor: «actor» package
subject = container("UMLUseCaseSubject", ucp, "Doctor Pointera")

UCX, UCW = 400, 250
UC_SPEC = [  # key, name, top
    ("search", "Search doctors", 50),
    ("account", "Create an account", 118),
    ("slots", "View a doctor's free slots", 186),
    ("login", "Log in", 290),
    ("logout", "Log out", 358),
    ("book", "Book an appointment", 470),
    ("nl", "Book with the AI assistant", 560),
    ("mine", "View my appointments", 650),
    ("cancel", "Cancel an appointment", 740),
    ("notes", "Read visit notes", 830),
    ("profile", "Set up my profile", 950),
    ("hours", "Define weekly hours", 1040),
    ("schedule", "View daily schedule", 1130),
    ("confirm", "Confirm a request", 1220),
    ("decline", "Decline a request", 1310),
    ("done", "Mark a visit done", 1400),
    ("write", "Write visit notes", 1490),
]
UC = {k: container("UMLUseCase", ucp, n) for k, n, _ in UC_SPEC}

NOCOMP = {"suppressAttributes": True, "suppressOperations": True}
dUC = diagram("UMLUseCaseDiagram", ucp, "01 Use case diagram")
node("UMLUseCaseSubjectView", dUC, subject, 300, 10, 440, 1560)
VA = {
    "visitor": node("UMLActorView", dUC, visitor, 60, 100, 60, 90, **NOCOMP),
    "user": node("UMLActorView", dUC, user_a, 60, 290, 60, 90, **NOCOMP),
    "patient": node("UMLActorView", dUC, patient, 170, 630, 60, 90, **NOCOMP),
    "doctor": node("UMLActorView", dUC, doctor, 60, 1175, 60, 90, **NOCOMP),
}
vGem = node("UMLPackageView", dUC, gemini, 820, 555, 170, 60)
VU = {k: node("UMLUseCaseView", dUC, UC[k], UCX, t, UCW, 50, **NOCOMP) for k, _, t in UC_SPEC}


def assoc(owner, a, b, d=None, va=None, vb=None, name=None, m1=None, m2=None, nav2=None, stereotype=None):
    kw = {}
    if name:
        kw["name"] = name
    if stereotype:
        kw["stereotype"] = stereotype
    asc = el("UMLAssociation", owner, **kw)
    e1 = {"_type": "UMLAssociationEnd", "_id": nid(), "_parent": ref(asc), "reference": ref(a)}
    e2 = {"_type": "UMLAssociationEnd", "_id": nid(), "_parent": ref(asc), "reference": ref(b)}
    if m1:
        e1["multiplicity"] = m1
    if m2:
        e2["multiplicity"] = m2
    if nav2:
        e2["navigable"] = nav2
        e1["navigable"] = "nonnavigable"
    asc["end1"], asc["end2"] = e1, e2
    if d is not None:
        edge("UMLAssociationView", d, asc, va, vb)
    return asc


ACT = {"visitor": visitor, "user": user_a, "patient": patient, "doctor": doctor}
for actor, keys in [("visitor", ["search", "account", "slots"]),
                    ("user", ["login", "logout"]),
                    ("patient", ["book", "nl", "mine", "cancel", "notes"]),
                    ("doctor", ["profile", "hours", "schedule", "confirm", "decline", "done"])]:
    for k in keys:
        assoc(ACT[actor], ACT[actor], UC[k], dUC, VA[actor], VU[k])
        av, uv = VA[actor], VU[k]
        dUC["ownedViews"][-1]["points"] = (f"{av['left'] + av['width']}:{av['top'] + 40};"
                                           f"{uv['left']}:{uv['top'] + uv['height'] // 2}")
# secondary actor: association from the use case to the «actor» package, labelled «Secondary»
assoc(UC["nl"], UC["nl"], gemini, dUC, VU["nl"], vGem, stereotype="Secondary")

for child, parent in [("user", "visitor"), ("patient", "user"), ("doctor", "user")]:
    g = el("UMLGeneralization", ACT[child], source=ref(ACT[child]), target=ref(ACT[parent]))
    edge("UMLGeneralizationView", dUC, g, VA[child], VA[parent])

R = UCX + UCW  # right edge of the use case column
inc = el("UMLInclude", UC["book"], source=ref(UC["book"]), target=ref(UC["slots"]))
edge("UMLIncludeView", dUC, inc, VU["book"], VU["slots"], lineStyle=0,
     points=f"{R - 20}:{495};{R + 20}:495;{R + 20}:211;{R - 20}:211")
inc2 = el("UMLInclude", UC["nl"], source=ref(UC["nl"]), target=ref(UC["book"]))
edge("UMLIncludeView", dUC, inc2, VU["nl"], VU["book"])
ext = el("UMLExtend", UC["write"], source=ref(UC["write"]), target=ref(UC["done"]))
edge("UMLExtendView", dUC, ext, VU["write"], VU["done"])

# ---------------------------------------------------------------- 2. Domain model
dm = container("UMLPackage", root, "Domain Model")


def attrs(owner, spec):
    out = []
    for s in spec:
        name, typ = s.split(":")
        out.append({"_type": "UMLAttribute", "_id": nid(), "_parent": ref(owner), "name": name.strip(),
                    "type": typ.strip(), "visibility": "private"})
    return out


def ops(owner, spec, vis="public"):
    out = []
    for s in spec:
        name, ret = s.rsplit(":", 1)
        o = {"_type": "UMLOperation", "_id": nid(), "_parent": ref(owner), "name": name.split("(")[0].strip(),
             "visibility": vis, "parameters": []}
        params = name[name.index("(") + 1:name.rindex(")")].strip()
        for p in [p for p in params.split(",") if p.strip()]:
            pn, pt = p.split(":")
            o["parameters"].append({"_type": "UMLParameter", "_id": nid(), "_parent": ref(o),
                                    "name": pn.strip(), "type": pt.strip()})
        if ret.strip():
            o["parameters"].append({"_type": "UMLParameter", "_id": nid(), "_parent": ref(o),
                                    "type": ret.strip(), "direction": "return"})
        out.append(o)
    return out


def klass(owner, name, a=(), o=(), **kw):
    c = container("UMLClass", owner, name, **kw)
    c["attributes"] = attrs(c, a)
    c["operations"] = ops(c, o)
    return c


def enum(owner, name, lits, o=()):
    e = container("UMLEnumeration", owner, name)
    e["literals"] = [{"_type": "UMLEnumerationLiteral", "_id": nid(), "_parent": ref(e), "name": l}
                     for l in lits]
    e["operations"] = ops(e, o)
    return e


user = klass(dm, "User", ["id: Long", "email: String", "passwordHash: String", "fullName: String",
                          "phone: String", "role: Role", "createdAt: Instant"])
profile = klass(dm, "DoctorProfile", ["id: Long", "specialization: String", "clinicAddress: String",
                                      "city: String", "consultationFee: BigDecimal", "bio: String",
                                      "slotDurationMinutes: Integer"])
avail = klass(dm, "DoctorAvailability", ["id: Long", "dayOfWeek: DayOfWeek", "startTime: LocalTime",
                                         "endTime: LocalTime"])
appt = klass(dm, "Appointment", ["id: Long", "appointmentDate: LocalDate", "startTime: LocalTime",
                                 "endTime: LocalTime", "status: AppointmentStatus", "reasonForVisit: String",
                                 "doctorNotes: String", "version: Long", "createdAt: Instant"])
role = enum(dm, "Role", ["PATIENT", "DOCTOR"])
status = enum(dm, "AppointmentStatus", ["PENDING", "CONFIRMED", "COMPLETED", "CANCELLED"],
              ["canMoveTo(next: AppointmentStatus): boolean"])

dCD = diagram("UMLClassDiagram", dm, "02 Class diagram (domain model)")
vUser = node("UMLClassView", dCD, user, 40, 40, 240, 150)
vProfile = node("UMLClassView", dCD, profile, 520, 40, 270, 150)
vAvail = node("UMLClassView", dCD, avail, 1000, 40, 240, 100)
vAppt = node("UMLClassView", dCD, appt, 520, 330, 270, 190)
vRole = node("UMLEnumerationView", dCD, role, 40, 330, 160, 80)
vStatus = node("UMLEnumerationView", dCD, status, 1000, 330, 290, 120)
assoc(dm, user, profile, dCD, vUser, vProfile, "has", "1", "0..1")
assoc(dm, profile, avail, dCD, vProfile, vAvail, "works during", "1", "*")
assoc(dm, user, appt, dCD, vUser, vAppt, "books (as patient)", "1", "*")
assoc(dm, profile, appt, dCD, vProfile, vAppt, "receives", "1", "*")
assoc(dm, user, role, dCD, vUser, vRole, None, "0..*", "1", "navigable")
assoc(dm, appt, status, dCD, vAppt, vStatus, None, "0..*", "1", "navigable")

# ---------------------------------------------------------------- 3. Integration classes
ip = container("UMLPackage", root, "Server integration")
cAC = klass(ip, "AppointmentController", o=["book(me: AuthUser, request: AppointmentRequest): AppointmentResponse",
                                             "mine(me: AuthUser): List<AppointmentResponse>"],
            stereotype="RestController")
cAsC = klass(ip, "AssistantController", o=["status(): Map<String, Boolean>",
                                           "booking(me: AuthUser, request: AssistantRequest): AssistantResponse"],
             stereotype="RestController")
cAS = klass(ip, "AppointmentService", o=["availableSlots(doctorId: Long, date: LocalDate): List<LocalTime>",
                                         "book(actor: AuthUser, req: AppointmentRequest): AppointmentResponse",
                                         "updateStatus(actor: AuthUser, id: Long, next: AppointmentStatus, notes: String): AppointmentResponse"],
            stereotype="Service")
cBAS = klass(ip, "BookingAssistantService", o=["isEnabled(): boolean",
                                               "handle(user: AuthUser, request: AssistantRequest): AssistantResponse"],
             stereotype="Service")
iCP = container("UMLInterface", ip, "ChatProvider", stereotype="adapter")
iCP["operations"] = ops(iCP, ["name(): String", "isConfigured(): boolean",
                              "chat(messages: List<Message>, json: boolean, maxTokens: int): String"])
cOAI = klass(ip, "OpenAiCompatibleChatProvider", o=["chat(messages: List<Message>, json: boolean, maxTokens: int): String"],
             stereotype="connector")
iRepo = container("UMLInterface", ip, "AppointmentRepository", stereotype="JPA repository")
iRepo["operations"] = ops(iRepo, ["findForDoctorOnDate(doctorId: Long, date: LocalDate): List<Appointment>",
                                  "findForPatient(patientId: Long): List<Appointment>"])

dIC = diagram("UMLClassDiagram", ip, "03 Class diagram - server integration (adapter and connectors)")
V = {
    "ac": node("UMLClassView", dIC, cAC, 40, 40, 470, 80),
    "asc": node("UMLClassView", dIC, cAsC, 640, 40, 500, 80),
    "as": node("UMLClassView", dIC, cAS, 20, 240, 560, 100),
    "bas": node("UMLClassView", dIC, cBAS, 660, 240, 460, 80),
    "cp": node("UMLInterfaceView", dIC, iCP, 660, 430, 460, 100, stereotypeDisplay="label"),
    "oai": node("UMLClassView", dIC, cOAI, 660, 640, 460, 80),
    "repo": node("UMLInterfaceView", dIC, iRepo, 20, 430, 560, 90, stereotypeDisplay="label"),
}


def dep(owner, a, b, va, vb, name="use"):
    d_ = el("UMLDependency", owner, source=ref(a), target=ref(b), stereotype=name)
    edge("UMLDependencyView", dIC, d_, va, vb)


dep(ip, cAC, cAS, V["ac"], V["as"])
dep(ip, cAsC, cBAS, V["asc"], V["bas"])
dep(ip, cBAS, cAS, V["bas"], V["as"])
dep(ip, cBAS, iCP, V["bas"], V["cp"])
dep(ip, cAS, iRepo, V["as"], V["repo"])
real = el("UMLInterfaceRealization", cOAI, source=ref(cOAI), target=ref(iCP))
edge("UMLInterfaceRealizationView", dIC, real, V["oai"], V["cp"])

# ---------------------------------------------------------------- 4-6. Sequence diagrams
interactions = container("UMLPackage", root, "Interactions")


def sequence(title, parts, msgs, alt=None):
    """parts: list of (name, actor_or_None); msgs: list of (from, to, text, sort)."""
    col = container("UMLCollaboration", interactions, title)
    col["attributes"] = []
    inter = container("UMLInteraction", col, title, messages=[], participants=[], fragments=[])
    d = diagram("UMLSequenceDiagram", inter, title)
    n = len(parts)
    gap = 200
    height = 140 + 50 * len(msgs) + (100 if alt else 0)
    view("UMLFrameView", d, d, left=5, top=5, width=gap * n + 40, height=height + 40)
    L, LV, LP = {}, {}, {}
    for i, (pname, actor) in enumerate(parts):
        att = {"_type": "UMLAttribute", "_id": nid(), "_parent": ref(col), "name": "" if actor is not None else pname}
        if actor is not None:
            att["type"] = ref(actor)
        col["attributes"].append(att)
        ll = {"_type": "UMLLifeline", "_id": nid(), "_parent": ref(inter), "name": "" if actor is not None else pname,
              "represent": ref(att), "isMultiInstance": False}
        inter["participants"].append(ll)
        lv_id, nc_id, lp_id = nid(), nid(), nid()
        lv = {"_type": "UMLSeqLifelineView", "_id": lv_id, "_parent": ref(d), "model": ref(ll),
              "subViews": [
                  {"_type": "UMLNameCompartmentView", "_id": nc_id, "_parent": {"$ref": lv_id}, "model": ref(ll)},
                  {"_type": "UMLLinePartView", "_id": lp_id, "_parent": {"$ref": lv_id}, "model": ref(ll)}],
              "left": 25 + i * gap, "top": 40, "width": 160, "height": height,
              "stereotypeDisplay": "icon" if actor is not None else "label",
              "nameCompartment": {"$ref": nc_id}, "linePart": {"$ref": lp_id}}
        d["ownedViews"].append(lv)
        L[pname], LV[pname], LP[pname] = ll, lv, {"_id": lp_id}
    y = 120
    first_alt_y = None
    for idx, (a, b, text, sort) in enumerate(msgs):
        if alt and idx == alt["start"]:
            y += 30
            first_alt_y = y - 25
        if alt and idx == alt.get("split"):
            y += 40
            split_y = y - 40
        m = {"_type": "UMLMessage", "_id": nid(), "_parent": ref(inter), "name": text,
             "source": ref(L[a]), "target": ref(L[b]), "messageSort": sort}
        inter["messages"].append(m)
        x1 = LV[a]["left"] + 80
        x2 = LV[b]["left"] + 80
        pts = f"{x1}:{y};{x1 + 40}:{y};{x1 + 40}:{y + 18};{x1}:{y + 18}" if a == b else f"{x1}:{y};{x2}:{y}"
        view("UMLSeqMessageView", d, m, tail=ref(LP[a]), head=ref(LP[b]), points=pts)
        y += 46 + (14 if a == b else 0)
    if alt:
        cf = {"_type": "UMLCombinedFragment", "_id": nid(), "_parent": ref(inter),
              "interactionOperator": "alt", "operands": []}
        for g in alt["guards"]:
            cf["operands"].append({"_type": "UMLInteractionOperand", "_id": nid(), "_parent": ref(cf),
                                   "guard": g})
        inter["fragments"].append(cf)
        top, width, h = first_alt_y, gap * n, y - first_alt_y
        cfv_id, comp_id = nid(), nid()
        bounds = [top + 25, split_y, y]
        ops_views = []
        for i, opnd in enumerate(cf["operands"]):
            ov_id, gl_id = nid(), nid()
            ops_views.append({"_type": "UMLInteractionOperandView", "_id": ov_id, "_parent": {"$ref": comp_id},
                              "model": ref(opnd),
                              "subViews": [{"_type": "LabelView", "_id": gl_id, "_parent": {"$ref": ov_id},
                                            "font": "Arial;13;0", "left": 30, "top": bounds[i] + 8,
                                            "height": 13, "text": f"[{opnd['guard']}]", "horizontalAlignment": 2}],
                              "left": 20, "top": bounds[i], "width": width, "height": bounds[i + 1] - bounds[i],
                              "guardLabel": {"$ref": gl_id}})
        comp = {"_type": "UMLInteractionOperandCompartmentView", "_id": comp_id, "_parent": {"$ref": cfv_id},
                "model": ref(cf), "subViews": ops_views, "left": 20, "top": top + 25, "width": width,
                "height": h - 25}
        d["ownedViews"].append({"_type": "UMLCombinedFragmentView", "_id": cfv_id, "_parent": ref(d),
                                "model": ref(cf), "subViews": [comp], "left": 20, "top": top,
                                "width": width, "height": h, "operandCompartment": {"$ref": comp_id}})
    return d


sequence("04 Sequence diagram - Book an appointment",
         [("Patient", patient), ("React client", None), ("DoctorController", None),
          ("AppointmentController", None), ("AppointmentService", None), ("MySQL", None)],
         [("Patient", "React client", "choose doctor and day", "synchCall"),
          ("React client", "DoctorController", "GET /api/doctors/{id}/slots?date=", "synchCall"),
          ("DoctorController", "AppointmentService", "availableSlots(id, date)", "synchCall"),
          ("AppointmentService", "MySQL", "weekly hours + active appointments", "synchCall"),
          ("AppointmentService", "React client", "free slots [09:00, 09:30, ...]", "reply"),
          ("Patient", "React client", "pick 09:30 and confirm", "synchCall"),
          ("React client", "AppointmentController", "POST /api/appointments", "synchCall"),
          ("AppointmentController", "AppointmentService", "book(patient, request)", "synchCall"),
          ("AppointmentService", "MySQL", "SELECT doctor FOR UPDATE (row lock)", "synchCall"),
          ("AppointmentService", "AppointmentService", "slot still free? within 90 days?", "synchCall"),
          ("AppointmentService", "MySQL", "INSERT appointment (PENDING)", "synchCall"),
          ("AppointmentService", "React client", "201 Created {appointment}", "reply"),
          ("AppointmentService", "React client", "409 Conflict: slot no longer available", "reply")],
         alt={"start": 10, "split": 12, "guards": ["slot free", "slot taken meanwhile"]})

sequence("05 Sequence diagram - Log in",
         [("User", user_a), ("React client", None), ("AuthController", None), ("AuthService", None),
          ("JwtAuthFilter", None), ("MySQL", None)],
         [("User", "React client", "email + password", "synchCall"),
          ("React client", "AuthController", "POST /api/auth/login (JSON)", "synchCall"),
          ("AuthController", "AuthService", "login(request, clientIp)", "synchCall"),
          ("AuthService", "AuthService", "rate limit: 5 failures / 15 min", "synchCall"),
          ("AuthService", "MySQL", "find user by email", "synchCall"),
          ("AuthService", "AuthService", "BCrypt verify password", "synchCall"),
          ("AuthService", "AuthController", "User", "reply"),
          ("AuthController", "React client", "200 {user} + Set-Cookie dp_token (HttpOnly)", "reply"),
          ("React client", "JwtAuthFilter", "GET /api/auth/me (cookie)", "synchCall"),
          ("JwtAuthFilter", "JwtAuthFilter", "verify JWT signature and expiry", "synchCall"),
          ("JwtAuthFilter", "MySQL", "load user (current role)", "synchCall"),
          ("JwtAuthFilter", "React client", "200 {id, fullName, role}", "reply")])

sequence("06 Sequence diagram - AI booking assistant",
         [("Patient", patient), ("React client", None), ("AssistantController", None),
          ("BookingAssistantService", None), ("AppointmentService", None), ("MySQL", None),
          ("ChatProvider (Gemini)", None)],
         [("Patient", "React client", "\"3andi wja3 fi sadri, ghodwa ba3d el dhohr\"", "synchCall"),
          ("React client", "AssistantController", "POST /api/assistant/booking", "synchCall"),
          ("AssistantController", "BookingAssistantService", "handle(patient, request)", "synchCall"),
          ("BookingAssistantService", "BookingAssistantService", "rate limit (20 / 10 min)", "synchCall"),
          ("BookingAssistantService", "MySQL", "specialties, cities, doctor names", "synchCall"),
          ("BookingAssistantService", "ChatProvider (Gemini)", "chat(catalogue + conversation, json)", "synchCall"),
          ("ChatProvider (Gemini)", "BookingAssistantService", "JSON intent {specialty, day, time}", "reply"),
          ("BookingAssistantService", "BookingAssistantService", "validate every field", "synchCall"),
          ("BookingAssistantService", "AppointmentService", "availableSlots(doctor, day)", "synchCall"),
          ("AppointmentService", "MySQL", "weekly hours + active appointments", "synchCall"),
          ("BookingAssistantService", "React client", "reply + up to 3 real proposals", "reply"),
          ("Patient", "React client", "Book this", "synchCall"),
          ("React client", "AppointmentService", "POST /api/appointments (normal booking path)", "synchCall")])

# ---------------------------------------------------------------- 7. State machine
sm = container("UMLStateMachine", dm, "Appointment lifecycle")
region = {"_type": "UMLRegion", "_id": nid(), "_parent": ref(sm), "vertices": [], "transitions": []}
sm["regions"] = [region]


def vertex(type_, name=None, **kw):
    v = {"_type": type_, "_id": nid(), "_parent": ref(region), **kw}
    if name:
        v["name"] = name
    region["vertices"].append(v)
    return v


init = vertex("UMLPseudostate", kind="initial")
sP, sCf, sCo, sCa = (vertex("UMLState", n) for n in ["PENDING", "CONFIRMED", "COMPLETED", "CANCELLED"])
fin = vertex("UMLFinalState")
dSM = diagram("UMLStatechartDiagram", sm, "07 State machine diagram - Appointment")
SV = {
    "init": node("UMLPseudostateView", dSM, init, 40, 175, 20, 20),
    "P": node("UMLStateView", dSM, sP, 200, 155, 150, 60),
    "Cf": node("UMLStateView", dSM, sCf, 560, 155, 150, 60),
    "Co": node("UMLStateView", dSM, sCo, 920, 155, 150, 60),
    "Ca": node("UMLStateView", dSM, sCa, 560, 400, 150, 60),
    "fin": node("UMLFinalStateView", dSM, fin, 1180, 418, 26, 26),
}
for a, b, label, va, vb in [
    (init, sP, "patient books a free slot", "init", "P"),
    (sP, sCf, "doctor confirms", "P", "Cf"),
    (sP, sCa, "patient cancels / doctor declines", "P", "Ca"),
    (sCf, sCo, "doctor marks done [after start time]", "Cf", "Co"),
    (sCf, sCa, "patient or doctor cancels", "Cf", "Ca"),
    (sCo, fin, "", "Co", "fin"),
    (sCa, fin, "", "Ca", "fin"),
]:
    t = {"_type": "UMLTransition", "_id": nid(), "_parent": ref(region), "source": ref(a), "target": ref(b),
         "kind": "external"}
    if label:
        t["name"] = label
    region["transitions"].append(t)
    edge("UMLTransitionView", dSM, t, SV[va], SV[vb])

# ---------------------------------------------------------------- 8. Deployment (3-tier)
dp = container("UMLPackage", root, "Deployment")
nClient = container("UMLNode", dp, "Client workstation: web browser", stereotype="tier 1")
nApp = container("UMLNode", dp, "Application server: Spring Boot 3.5 on embedded Tomcat", stereotype="tier 2")
nDb = container("UMLNode", dp, "Data server: MySQL 8", stereotype="tier 3")
nAi = container("UMLNode", dp, "Google Gemini API", stereotype="external service")
aSpa = container("UMLArtifact", nClient, "React SPA (Vite build)")
aJar = container("UMLArtifact", nApp, "doctor-pointera-server.jar")
aDb = container("UMLArtifact", nDb, "doctor_pointera schema")
dDP = diagram("UMLDeploymentDiagram", dp, "08 Deployment diagram - 3-tier Client-Server")
DV = {
    "c": node("UMLNodeView", dDP, nClient, 40, 100, 300, 200),
    "a": node("UMLNodeView", dDP, nApp, 480, 80, 420, 240),
    "d": node("UMLNodeView", dDP, nDb, 1040, 100, 300, 200),
    "g": node("UMLNodeView", dDP, nAi, 520, 470, 340, 140),
}
node("UMLArtifactView", dDP, aSpa, 80, 200, 220, 50)
node("UMLArtifactView", dDP, aJar, 560, 200, 260, 50)
node("UMLArtifactView", dDP, aDb, 1080, 200, 220, 50)


def cpath(a, b, va, vb, name):
    asc = el("UMLCommunicationPath", dp, name=name)
    asc["end1"] = {"_type": "UMLAssociationEnd", "_id": nid(), "_parent": ref(asc), "reference": ref(a)}
    asc["end2"] = {"_type": "UMLAssociationEnd", "_id": nid(), "_parent": ref(asc), "reference": ref(b)}
    edge("UMLCommunicationPathView", dDP, asc, va, vb)


cpath(nClient, nApp, DV["c"], DV["a"], "HTTPS: REST / JSON")
cpath(nApp, nDb, DV["a"], DV["d"], "JDBC (MySQL Connector/J)")
cpath(nApp, nAi, DV["a"], DV["g"], "HTTPS: OpenAI-compatible REST")

out = sys.argv[1] if len(sys.argv) > 1 else "DoctorPointera.mdj"
with open(out, "w", encoding="utf-8") as f:
    json.dump(project, f, indent=1, ensure_ascii=False)
print("wrote", out, _n, "ids")

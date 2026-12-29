# The Bedrock half of the pack. The same formulas as Rig.java.
import uuid
SWING,STRIDE,WADDLE=30,18,2.5
def write(w,COLORS):
    V='variable.'; P=lambda n: f"query.property('stubby:{n}')"; ease=lambda a,to,k: f"{V}{a} = {V}{a} + ({to} - {V}{a}) * math.min(1, query.delta_time * {k});"
    pre=[ease('v',"math.min(1, query.modified_move_speed) * 4",8),ease('sw',f"{P('swell')} / 10",10),ease('m',f"({V}v < 0.05 ? 0 : math.min(1, {V}v / 1.2))",8),
         f"{V}hy = math.clamp(query.target_y_rotation, -70, 70);",f"{V}hp = math.clamp(query.target_x_rotation, -40, 40);",f"{V}p = math.mod({V}p + math.min(0.3, query.delta_time * 20 * math.min(0.14, {V}v / {STRIDE})), 1);",
         f"{V}g = math.pow({V}sw, 4);",f"{V}ro = {WADDLE} * {V}m * math.sin({V}p * 360);"]
    A={'root':{"scale":[f"1 + 0.4 * {V}g",f"1 + 0.1 * {V}g",f"1 + 0.4 * {V}g"]},'body':{"rotation":[0,0,V+'ro']},'head':{"rotation":[V+'hp',V+'hy',f"-0.6 * {V}ro"]}}
    for q,ph in(('r',0),('l',.5)):
        pre+=[f"{V}a{q} = {SWING} * {V}m * math.cos(({V}p + {ph}) * 360);",
              f"{V}y{q} = 4 * math.cos({V}a{q}) + ({V}a{q} > 0 ? 2 : 3.3) * math.abs(math.sin({V}a{q})) - 4 + 0.8 * {V}m * math.max(0, -math.sin(({V}p + {ph}) * 360));"]
        for i in(0,1): A[f'leg_{q}{i}']={"rotation":[f"-{V}a{q}",0,0],"position":[0,f"{V}y{q}",0]}
    w('bpack/animations/stubby.json',{"format_version":"1.8.0","animations":{"animation.stubby.all":{"loop":True,"bones":A}}})
    for c in COLORS:
        w(f'bpack/entity/{c}.entity.json',{"format_version":"1.10.0","minecraft:client_entity":{"description":{"identifier":f"stubbies:{c}","materials":{"default":"entity_alphatest"},"textures":{"default":f"textures/entity/stubby_{c}","flash":f"textures/entity/stubby_{c}_flash"},"geometry":{"default":f"geometry.stubby.{c}"},
          "scripts":{"initialize":[f"{V}{x} = 0;" for x in('v','sw','m','hy','hp','p','g','ro','ar','al','yr','yl')],"pre_animation":pre,"animate":["all"]},"animations":{"all":"animation.stubby.all"},"render_controllers":["controller.render.stubby"]}}})
    w('bpack/render_controllers/stubby.json',{"format_version":"1.8.0","render_controllers":{"controller.render.stubby":{"arrays":{"textures":{"Array.skins":["Texture.default","Texture.flash"]}},"geometry":"Geometry.default","materials":[{"*":"Material.default"}],"textures":[f"Array.skins[math.mod({P('swell')}, 2)]"]}}})
    u=lambda s: str(uuid.uuid5(uuid.NAMESPACE_DNS,'stubbies.'+s))
    w('bpack/manifest.json',{"format_version":2,"header":{"name":"Stubby creepers","description":"Short creepers, one for each biome","uuid":u('pack'),"version":[0,3,0],"min_engine_version":[1,21,0]},"modules":[{"type":"resources","uuid":u('module'),"version":[0,3,0]}]})
    w('bpack/textures/textures_list.json',[f"textures/entity/stubby_{c}{t}" for c in COLORS for t in('','_flash')])

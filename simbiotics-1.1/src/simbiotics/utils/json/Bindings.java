package simbiotics.utils.json;

import simbiotics.library.structures.Pair;
import simbiotics.utils.resolvers.SimbioticsClassResolver;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 08/11/17.
 */
public class Bindings {

    public static HashMap<String, ArrayList> bindings = new HashMap<>();
    public static HashMap<Pair<String, String>, String> types = new HashMap();

    public static void addBinding(Class class_obj, Field... targets){
        String class_name = class_obj.getSimpleName();

        ArrayList target_list = new ArrayList();
        for(Field field : targets){
            String field_name = field.getName();
            target_list.add(field_name);
            types.put(new Pair(class_name, field_name), field.getType().getSimpleName());
        }
        bindings.put(class_name, target_list);
    }
    public static void addBinding(Class class_obj, String... targets){
        try{
            String class_name = class_obj.getSimpleName();

            ArrayList target_list = new ArrayList();
            for(String target : targets){
                Field field = class_obj.getField(target);
                String field_name = field.getName();
                target_list.add(field_name);
                types.put(new Pair(class_name, field_name), field.getType().getSimpleName());
            }
            bindings.put(class_name, target_list);
        }catch(Exception e){
            e.printStackTrace();
            System.err.println("Bindings.addBinding() : Error! Could not add binding [class = "+class_obj+"]");
        }
    }
    public static boolean isStructureType(String type){
        return type.equals("ArrayList") || type.equals("HashMap");
    }

    public static ArrayList encodeStructure(String the_type, String the_property, Object the_object){

        ArrayList structure_list = new ArrayList();
        if(the_type == null){
            return new ArrayList();
        }if(the_type.equals("ArrayList")){
            ArrayList temp = (ArrayList) the_object;
            int n = 0;
            for(Object item : temp){
                String item_type = item.getClass().getSimpleName();
                Class a_class = SimbioticsClassResolver.findClassByName(item_type);

                if(isPrimitiveType(item_type))
                    structure_list.add(item);
                else if(isStructureType(item_type))
                    structure_list.add(encodeStructure(item_type, item));
                else if(a_class.isEnum()){
                    structure_list.add(((Enum)item).name().replaceAll("\\p{Cntrl}", ""));
                } else {
                    try{


                        HashMap inner_entry = new HashMap();
                        inner_entry.put("id", item_type+"_"+(n++));
                        inner_entry.put("data", JSONPipe.getJSONData(item));

                        //inner_entry.put("data", (ArrayList) item.getClass().getDeclaredMethod("getJSONData").invoke(item));
                        structure_list.add(inner_entry);
                    }catch(IllegalAccessException e){
                        e.printStackTrace();
                    }catch(InvocationTargetException e){
                        e.printStackTrace();
                    }catch(NoSuchMethodException e){
                        e.printStackTrace();
                    }catch(Exception e){
                        e.printStackTrace();
                    }
                }
            }
        }else if(the_type.equals("HashMap")){
            HashMap<Object, Object> some_map = (HashMap) the_object;

            int n = 0;
            for(Map.Entry some_entry : some_map.entrySet()){
                Object item = some_entry.getValue();
                String item_type = item.getClass().getSimpleName();
                if(isPrimitiveType(item_type))
                    structure_list.add(item);
                else if(isStructureType(item_type))
                    structure_list.add(encodeStructure(item_type, item));
                else {
                    try{
                        HashMap inner_entry = new HashMap();
                        inner_entry.put("id", item_type+"_"+(n++));
                        inner_entry.put("data", JSONPipe.getJSONData(item));
                        structure_list.add(inner_entry);
                    }catch(IllegalAccessException e){
                        e.printStackTrace();
                    }catch(InvocationTargetException e){
                        e.printStackTrace();
                    }catch(NoSuchMethodException e){
                        e.printStackTrace();
                    }catch(Exception e){
                        e.printStackTrace();
                    }
                }
            }
        }else{

            HashMap inner_entry = new HashMap();
            inner_entry.put("id", the_property);
            try{
                inner_entry.put("data", the_object.getClass().getDeclaredMethod("getJSONData").invoke(the_object));
            }catch(Exception e){ e.printStackTrace(); }
            structure_list.add(inner_entry);
        }

        return structure_list;
    }



    public static ArrayList encodeStructure(String object_id, Object the_object){
        String type = null;

        type = the_object.getClass().getSimpleName();


        ArrayList structure_list = new ArrayList();
        if(type == null)
            return new ArrayList();
        if(type.equals("ArrayList")){
            //structure_list = (ArrayList) the_object;
            ArrayList temp_list = (ArrayList) the_object;
            for(Object obj : temp_list)
                structure_list.add(obj.toString());
        }else if(type.equals("HashMap")){
            HashMap<Object, Object> some_map = (HashMap) the_object;

            for(Map.Entry some_entry : some_map.entrySet()){

                Object value = some_entry.getValue();
                if(!isPrimitiveType(value.getClass().getSimpleName())){
                    ArrayList value_list = new ArrayList();
                    value_list = encodeStructure(value.getClass().getSimpleName(), value);
                    value = value_list;

                }

                HashMap inner_entry = new HashMap();
                inner_entry.put("id", some_entry.getKey());
                inner_entry.put("data", value);
                structure_list.add(inner_entry);
            }
        }
        return structure_list;
    }

    public static boolean isPrimitive(String the_class, String the_property){
        String type = types.get(new Pair(the_class, the_property));
        boolean is_primitive = false;
        if(type == null)
            return false;
        if(isPrimitiveType(type))
            is_primitive = true;
        return is_primitive;
    }
    public static boolean isPrimitiveType(String type){
        return type.equals("double") || type.equals("Double") || type.equals("int") || type.equals("Integer") || type.equals("boolean") || type.equals("Boolean") || type.equals("long") || type.equals("Long") || type.equals("String");
    }
    public static String getType(String the_class, String the_property){
        return types.get(new Pair(the_class, the_property));
    }

    public static boolean isBound(String the_class, String the_property){
        ArrayList properties = bindings.get(the_class);
        if(properties == null)
            return false;
        return properties.contains(the_property);
    }

    /*static {
        addBinding(SBMLModule.class, "sbml_model");
        addBinding(SBMLModule.class, "time_step");
        addBinding(SBMLModule.class, "sbml_time_step");
        addBinding(SBMLModule.class, "solver");

        addBinding(ConstantGrowth.class, "growth_rate");
        addBinding(ConstantGrowth.class, "deviation");

    }*/

    public static Object decodeStructure(String type, Object field_data, Object parent, Field... field){
        Object structure = null;

        Field the_field = null;
        if(field.length > 0)
            the_field = field[0];


        if(type == null)
            return new ArrayList();
        if(type.equals("ArrayList")){
            ArrayList new_data = new ArrayList();
            ArrayList array = (ArrayList) field_data;

            for(Object entry : array){

                String entry_type = entry.getClass().getSimpleName();
                if(isPrimitiveType(entry_type)){
                    new_data.add(entry);
                }else{
                    HashMap data_map = (HashMap) entry;
                    String field_id = String.valueOf(data_map.get("id"));
                    Object field_data_obj = data_map.get("data");

                    String new_id = "";
                    String[] tokens = field_id.split("_");
                    if(tokens.length > 1){
                        for(int i = 0; i < tokens.length - 1; i++)
                            new_id += tokens[i];
                        field_id = new_id;
                    }

                    Object field_obj = null;
                    try{
                        Class field_class = SimbioticsClassResolver.findClassByName(field_id);
                        if(field_class == null){
                            return new_data;
                        }else{
                            if(field_class.isEnum()){
                                String enum_name = String.valueOf(field_data_obj);
                                enum_name = enum_name.replace("[" ,"").replace("]", "");
                                enum_name = enum_name.replaceAll("\\p{Cntrl}", "");
                                field_obj = Enum.valueOf(field_class, enum_name);
                            }else{
                                field_obj = field_class.newInstance();
                            }
                        }
                    }catch(InstantiationException e){
                        e.printStackTrace();
                    }catch(IllegalAccessException e){
                        e.printStackTrace();
                    }


                    if(isPrimitiveType(field_id)){
                        new_data.add(entry);
                    }else if(isStructureType(field_id)){
                        new_data.add(decodeStructure(field_id, field_obj, field_data));
                    }else if(SimbioticsClassResolver.findClassByName(field_id).isEnum()){
                        Class the_class = SimbioticsClassResolver.findClassByName(field_id);
                        String enum_value = String.valueOf(field_data_obj);
                        enum_value = enum_value.replace("[","").replace("]","");
                        enum_value = enum_value.replaceAll("\\p{Cntrl}", "");
                        Enum the_enum = Enum.valueOf(the_class, enum_value);
                        new_data.add(enum_value);
                    } else {


                        try{
                            JSONPipe.loadJSONData(field_data_obj, field_obj);
                            new_data.add(field_obj);
                        }catch(Exception e){
                            e.printStackTrace();
                        }
                    }
                }


            }
            structure = new_data;
        }else if(type.equals("HashMap")){

            HashMap new_data = new HashMap();
            HashMap<String, Object> map = null;
            try{
                map = (HashMap) field_data;
            }catch(Exception e){
                ArrayList as_list = (ArrayList)field_data;

                for(Object obj : as_list){
                    HashMap inner_map = (HashMap) obj;
                    String inner_id  = (String) inner_map.get("id");
                    Object inner_obj = inner_map.get("data");

                    String value_type = getValueType(the_field);

                    if(isPrimitiveType(value_type)){
                        try{
                            new_data.put(inner_id, inner_obj);
                        }catch(Exception e1){
                            e1.printStackTrace();
                        }
                    }else if(isStructureType(value_type)){
                            try{
                                new_data.put(inner_id, decodeStructure(value_type, inner_obj, field_data));
                            }catch(Exception e1){
                                e1.printStackTrace();
                            }
                    }else{
                        String target_class_name = "";
                        String[] tokens = inner_id.split("_");
                        if(tokens.length > 1){
                            for(int i = 0; i < tokens.length - 1; i++)
                                target_class_name += tokens[i];
                        }else{
                            target_class_name = inner_id;
                        }

                        try{
                            Object field_obj = null;
                            field_obj = SimbioticsClassResolver.findClassByName(target_class_name).newInstance();
                            JSONPipe.loadJSONData(inner_obj, field_obj);
                            new_data.put(inner_id, field_obj);
                        }catch(Exception e1){
                            e1.printStackTrace();
                        }

                    }

                }

                return new_data;
            }


            int n = 0;
            String species_id = null;
            ArrayList species_data = null;
            for(Map.Entry<String, Object> entry : map.entrySet()){
                String the_id = entry.getKey();
                Object entry_value = entry.getValue();

                if(n++ % 2 == 0){
                    species_id = (String) entry_value;
                    String[] tokens = species_id.split("_");
                    String new_id = "";
                    if(tokens.length > 1){
                        for(int i = 0; i < tokens.length - 1; i++)
                            new_id += tokens[i];
                        species_id = new_id;
                    }

                }else{
                    species_data = (ArrayList) entry_value;
                }if(n % 2 == 0){
                    if(isPrimitiveType(species_id))
                        new_data.put(species_id, species_data);
                    else if(isStructureType(species_id))
                        new_data.put(species_id, decodeStructure(species_id, species_data, field_data));
                    else{
                        try{
                            Object new_obj = SimbioticsClassResolver.findClassByName(species_id).newInstance();
                            JSONPipe.loadJSONData(new_obj, entry_value);
                            new_data.put(species_id, new_obj);
                        }catch(Exception e){
                            new_data.put(species_id, species_data);
                            //new_data.put(species_id, Enum.valueOf(entry_value.getClass(), (String)species_data));
                        }
                    }
                }
            }
            structure = new_data;
        }
        return structure;
    }

    public static String getValueType(Field field){
        ParameterizedType pt = null;
        pt = (ParameterizedType)field.getGenericType();
        int n = 0;
        for(Type type : pt.getActualTypeArguments()){
            n++;
            if(n==2)
                return type.toString();
        }
        return null;
    }
}

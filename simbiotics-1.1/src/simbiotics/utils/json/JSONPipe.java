package simbiotics.utils.json;

import simbiotics.utils.resolvers.SimbioticsClassResolver;

import java.awt.*;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

/**
 * Created by jonny on 08/11/17.
 */
public class JSONPipe {
    public static ArrayList getJSONData(Object a_object) throws Exception {
        Class a_class = a_object.getClass();
        String class_name = a_class.getSimpleName();
        ArrayList field_list = new ArrayList();

        for(Field field : a_class.getFields()){
            Bindings.addBinding(a_class, field);

            Object field_data = null;
            Object field_tmp = null;
            String field_id = field.getName();

            Object field_obj = field.get(a_object);
            if(field_obj == null){
                field_tmp = null;
            }else{
                String field_type = field_obj.getClass().getSimpleName();

                if(Bindings.isPrimitiveType(field_type)){
                    field_tmp = field.get(a_object);
                }else if(Bindings.isStructureType(field_type)){
                    field_tmp = Bindings.encodeStructure(field_type, field_id, field.get(a_object));
                }else{
                    if(field_obj.getClass().isEnum()){
                        field_tmp = field_obj.toString();
                    }else if(field_obj.getClass().isArray()){
                        if(field_obj.getClass().getComponentType().getSimpleName().equals("double")){
                            field_tmp = Arrays.toString((double[]) field_obj);
                        }else if(field_obj.getClass().getComponentType().getSimpleName().equals("Double")){
                                field_tmp = Arrays.toString((Double[]) field_obj);
                        }else{
                            field_tmp = Arrays.toString((Object[]) field_obj);
                        }

                    }else if(field_type.equals("Color")){
                        Color the_colour = (Color) field_obj;
                        ArrayList colour_list = new ArrayList<>();

                        HashMap colour_data = new HashMap();
                        colour_data.put("id", "colour");
                        colour_data.put("data", the_colour.toString());
                        colour_list.add(colour_data);
                        field_tmp = colour_list;
                    }else{
                        field_tmp = JSONPipe.getJSONData(field_obj);
                    }
                }
            }

            field_data = field_tmp;
            HashMap site_data_obj = new HashMap();
            site_data_obj.put("id", field.getName());
            site_data_obj.put("data", field_data);
            field_list.add(site_data_obj);
        }

        return field_list;
    }



    public static void loadJSONData(Object json_data, Object a_object) throws NoSuchFieldException, IllegalAccessException, ClassNotFoundException, InstantiationException, NoSuchMethodException, InvocationTargetException{
        if(a_object == null)
            return;

        Class a_class = a_object.getClass();
        ArrayList data = (ArrayList) json_data;
        String class_name = a_class.getSimpleName();

        for(Object data_item : data){
            HashMap data_map = (HashMap) data_item;
            String field_id = String.valueOf(data_map.get("id"));
            Object field_data = data_map.get("data");

            Field field = a_class.getField(field_id);
            String type = field.getType().getSimpleName();
            if(field_data != null){

                if(!Bindings.isPrimitiveType(type)){
                    if(Bindings.isStructureType(type)){
                        field_data = Bindings.decodeStructure(type, field_data, a_object, field);
                    }else{
                        Class the_class = null;

                        if(type.contains("[]")){
                            Object ze_array = Array.newInstance(field.getType().getComponentType(), 3);
                            field_data = ze_array;

                        }else{
                            try{
                                the_class = SimbioticsClassResolver.findClassByName(type);
                            }catch(Exception e){
                                the_class = Class.forName(type);
                            }
                        }


                        if(the_class != null){
                            if(!the_class.isEnum()){
                                Object sub_class = the_class.newInstance();
                                JSONPipe.loadJSONData(field_data, sub_class);
                                field_data = sub_class;
                            }else{
                                field_data = Enum.valueOf(the_class, (String) field_data);
                            }
                        }
                    }
                }


                if(Bindings.isPrimitiveType(type)){
                    if(type.equals("int")){
                        int de_data = 0;
                        try{
                            de_data = Integer.valueOf(String.valueOf(field_data));
                        }catch(Exception e){
                            de_data = (int) Math.round(Double.valueOf(String.valueOf(field_data)));
                        }
                        field.set(a_object, de_data);
                    }else if(type.equals("Integer")){
                        Integer de_data = 0;
                        try{
                            de_data = Integer.valueOf(String.valueOf(field_data));
                        }catch(Exception e){
                            de_data = (int)Math.round(Double.valueOf(String.valueOf(field_data)));
                        }
                        field.set(a_object, de_data);
                    }else if(type.equals("double")){
                        double de_data = Double.valueOf(String.valueOf(field_data));
                        field.set(a_object, de_data);
                    }else if(type.equals("Double")){
                        double de_data = Double.valueOf(String.valueOf(field_data));
                        field.set(a_object, de_data);
                    }else if(type.equals("boolean")){
                        boolean de_data = Boolean.valueOf(String.valueOf(field_data));
                        field.set(a_object, de_data);
                    }else if(type.equals("Boolean")){
                        Boolean de_data = Boolean.valueOf(String.valueOf(field_data));
                        field.set(a_object, de_data);
                    }else if(type.equals("String")){
                        String de_data = String.valueOf(field_data);
                        field.set(a_object, de_data);
                    }
                }else{
                    field.set(a_object, field_data);
                }
            }
        }
    }
}

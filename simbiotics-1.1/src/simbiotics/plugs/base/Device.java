/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.plugs.base;

import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;
import simbiotics.utils.json.Bindings;
import simbiotics.utils.resolvers.SimbioticsClassResolver;
import simbiotics.core.model.Model;
import simbiotics.plugs.interfaces.iDevice;
import cx3dp.utilities.serialisation.CustomSerializable;
import simbiotics.utils.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

/**
 * Created by jonny on 15/09/15.
 */
public abstract class Device implements CustomSerializable, iDevice {
    @DomainBinding(target="devices")
    public String device_id = "";
    @TypeBinding(type="devices")
    public String device_type = "";
    public boolean single_shot = false,
                   active = true;

    public Device(){}
    public Device(String device_type){
        setDeviceId(device_type);
        setDeviceType(device_type);
    }
    public Device getCopy(){
        return null;
    }
    public void run(){}
    public void init(Model model){}

    public boolean isSingleShot(){
        return single_shot;
    }
    public void setSingleShot(boolean singleShot){
        this.single_shot = singleShot;
    }
    public boolean isActive(){ return active; }
    public void setActive(boolean active){
        this.active = active;
    }
    public String getDeviceId(){
        return device_id;
    }
    public void setDeviceId(String device_id){
        this.device_id = device_id;
    }
    public String getDeviceType(){
        return device_type;
    }
    public void setDeviceType(String device_key){
        this.device_type = device_key;
    }
    public void parseJSONParameters(JSONObject device_data){
        device_id = device_data.getString("device_id");
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        device_id = is.readUTF();
        active = is.readBoolean();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        os.writeUTF(device_id);
        os.writeBoolean(active);
    }

    public ArrayList getJSONData() throws Exception {

        String class_name = this.getClass().getSimpleName();
        ArrayList field_list = new ArrayList();

        System.out.println("Saving JSON data for object: " + class_name);


        for(Field field : this.getClass().getFields()){
            Bindings.addBinding(this.getClass(), field);

            Object field_data = null;
            Object field_tmp = null;
            String field_id = field.getName();
            System.out.println("\t->Field: " + field.getType().getSimpleName());
            System.out.println(Bindings.isBound(this.getClass().getSimpleName(), field.getName()));

            Object field_obj = field.get(this);
            if(field_obj == null){
                field_tmp = null;
            }else{
                String field_type = field_obj.getClass().getSimpleName();

                if(Bindings.isPrimitiveType(field_type)){
                    field_tmp = field.get(this);
                }else if(Bindings.isStructureType(field_type)){
                    System.out.println("outer: " + getClass().getSimpleName());
                    System.out.println("inner: " + field_type);

                    System.out.println("boefre eocnding struc: this=" + this + "\t fieldname=" + field.getName() + " fieldtype=" + field_type + "   fieldval=" + field.get(this));
                    field_tmp = Bindings.encodeStructure(field_type, field_id, field.get(this));
                }else{
                    if(field_obj.getClass().isEnum()){
                        field_tmp = field_obj.toString();
                    }else if(field_obj.getClass().isArray()){
                        field_tmp = Arrays.toString((double[]) field_obj);
                    }else{
                        Class sub_class = Class.forName(field_obj.getClass().getSimpleName());
                        field_tmp = sub_class.getDeclaredMethod("getJSONData").invoke(field.get(this));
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


    public void loadJSONData(Object json_data) throws NoSuchFieldException, IllegalAccessException, ClassNotFoundException, InstantiationException, NoSuchMethodException, InvocationTargetException{
        ArrayList data = (ArrayList)json_data;
        String class_name = this.getClass().getSimpleName();

        System.out.println("LOADING ENVIORNMENT INTERFACE");
        for(Object data_item : data){
            HashMap data_map = (HashMap) data_item;
            String field_id = String.valueOf(data_map.get("id"));
            Object field_data = data_map.get("data");

            System.out.println("->loading data: " + field_id + " -> " + field_data);
            Field field = this.getClass().getField(field_id);
            String type = field.getType().getSimpleName();

            System.out.println("\n\n\n->DEVICE field: " + type + "\t[" + field + "]");
            if(!Bindings.isPrimitiveType(type)){
                if(Bindings.isStructureType(type)){
                    System.out.println("->structure?");
                    field_data = Bindings.decodeStructure(type, field_data, this);
                }else{
                    System.out.println("->other? ["+type+"]");
                    Class the_class = null;

                    if(type.contains("[]")){
                        System.out.println("ITS AND ARRAY OF [" + field.getType().getComponentType() + "]");
                        System.err.println("ITS AND ARRAY OF [" + field.getType().getComponentType() + "]");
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
                        System.out.println("\n THE CLASS : " + the_class +" \n");
                        if(!the_class.isEnum()){
                            Object sub_class = the_class.newInstance();
                            System.out.println("\n\n\n ITS A CUSTOM OBJECT BRO!");
                            sub_class.getClass().getDeclaredMethod("loadJSONData", Object.class).invoke(sub_class, field_data);
                            field_data = sub_class;
                        }else{
                            System.out.println("->it's an enum!");
                            System.out.println("-->the data is: " + field_data);
                            field_data = Enum.valueOf(the_class, (String) field_data);
                        }
                    }
                }
            }

            field.set(this, field_data);

            System.out.println("->env iDEVIVCEEE nveterface SET FIELD: " + field.getName() + "("+field.getType()+") -> " + field_data);
            System.out.println("\n===========\n");


        }
    }
}

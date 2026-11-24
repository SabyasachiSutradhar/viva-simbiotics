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

package simbiotics.core.boundaries;

import simbiotics.utils.json.Bindings;
import simbiotics.utils.resolvers.SimbioticsClassResolver;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.core.model.World;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

/**
 * Created by jonny on 03/12/16.
 */
public class EnvironmentInterface {
    public Axis axis = Axis.X;
    public AxisFace axis_face = AxisFace.MIN;
    protected double plane;
    protected double[] dimensions;

    /** Constructor(s) **/
    public EnvironmentInterface(){}
    public EnvironmentInterface(Axis axis, AxisFace axis_face){
        setAxis(axis);
        setAxisFace(axis_face);
    }

    /** Resolve the shape of the interface **/
    public void resolveShape(){

        // get the coordinate this plane resides on this axis
        plane = World.getInstance().getBoundaryCondition(axis.ordinal(), axis_face.ordinal()).getPosition();

        // get the area of the plane by find the adjacent boundaries' sizes
        BoundaryCondition[][] adjacent_boundaries = World.getInstance().getBoundaryConditionsExcluding(axis.ordinal());
        dimensions = new double[2];
        dimensions[0] = adjacent_boundaries[0][0].position;
        dimensions[1] = adjacent_boundaries[1][0].position;
    }

    /** Get a random position on this interface **/
    public double[] getRandomPosition(double margin){
        double[] position = new double[3];
        position[axis.ordinal()] = plane;
        int n = 0;
        for(int i = 0; i < 3; i++)
            if(i != axis.ordinal())
                position[i] = -dimensions[n] + (Math.random() * (2*dimensions[n++]));

        // translate the position some margin from the interface place, such that the object is not colliding with the boundary
        switch(axis_face){
            case MAX:
                position[axis.ordinal()] -= margin;
                break;
            case MIN:
                position[axis.ordinal()] += margin;
                break;
        }

        return position;
    }

    /** Getters and setters **/
    public Axis getAxis(){
        return axis;
    }
    public void setAxis(Axis axis){
        this.axis = axis;
    }
    public AxisFace getAxisFace(){
        return axis_face;
    }
    public void setAxisFace(AxisFace axis_face){
        this.axis_face = axis_face;
    }
    public double getPlane(){
        return plane;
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
            String field_type = field_obj.getClass().getSimpleName();

            if(Bindings.isPrimitiveType(field_type)){
                field_tmp = field.get(this);
            }else if(Bindings.isStructureType(field_type)){
                System.out.println("outer: "+ getClass().getSimpleName());
                System.out.println("inner: " + field_type);

                System.out.println("boefre eocnding struc: this="+this+"\t fieldname="+field.getName() + " fieldtype="+field_type + "   fieldval="+field.get(this));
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

            System.out.println("->env iDEVIVCEEE nveterface SET FIELD: " + field.getName() + "(" + field.getType() + ") -> " + field_data);
            System.out.println("\n===========\n");


        }
    }


    public EnvironmentInterface getCopy(){
        EnvironmentInterface new_interface = new EnvironmentInterface();
        new_interface.axis = axis;
        new_interface.axis_face = axis_face;
        new_interface.plane = plane;
        new_interface.dimensions = dimensions.clone();
        return new_interface;
    }
}

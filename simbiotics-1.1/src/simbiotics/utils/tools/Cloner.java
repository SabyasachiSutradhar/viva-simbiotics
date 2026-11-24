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

package simbiotics.utils.tools;

import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.base.Device;
import simbiotics.plugs.base.Exporter;
import simbiotics.plugs.interfaces.iCopiable;

/**
 * Created by jonny on 11/08/16.
 */
public class Cloner {

    public static Object clone(Object data){
        if(data == null)
            return null;

        if(data instanceof iCopiable)
            return ((iCopiable)data).getCopy();
        return resolveCloneByClassName(data.getClass().getSimpleName(), data);
    }

    public static Object resolveCloneByClassName(String class_name, Object data){
        switch(class_name){
            case "Integer":
                return new Integer((Integer)data);
            case "Double":
                return new Double((Double)data);
            case "String":
                return new String((String)data);
            case "Boolean":
                return new Boolean((Boolean)data);
            case "String[]":
                String[] original_array = (String[])data;
                String[] string_array = new String[original_array.length];
                for(int i = 0; i < original_array.length; i++)
                    string_array[i] = new String(original_array[i]);
                return string_array;
        }
        return null;
    }

    public static Behaviour cloneBehaviour(Behaviour new_behaviour, Behaviour old_behaviour){
        new_behaviour.behaviour_id = old_behaviour.behaviour_id;
        new_behaviour.behaviour_type = old_behaviour.behaviour_type;
        new_behaviour.active = old_behaviour.active;
        new_behaviour.inheritance_probability = old_behaviour.inheritance_probability;
        return new_behaviour;
    }

    public static Exporter cloneExporter(Exporter new_exporter, Exporter old_exporter){
        new_exporter.exporter_id = old_exporter.exporter_id;
        new_exporter.exporter_type = old_exporter.exporter_type;
        new_exporter.period = old_exporter.period;
        new_exporter.file_extension = old_exporter.file_extension;
        new_exporter.file_path = old_exporter.file_path;
        new_exporter.start_time = old_exporter.start_time;
        return new_exporter;
    }

    public static Device cloneDevice(Device new_device, Device old_device){
        new_device.device_id = old_device.device_id;
        new_device.device_type = old_device.device_type;
        new_device.active = old_device.active;
        new_device.single_shot = old_device.single_shot;
        return new_device;
    }
}

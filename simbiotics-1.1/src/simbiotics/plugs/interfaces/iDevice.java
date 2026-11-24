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

package simbiotics.plugs.interfaces;

import simbiotics.core.model.Model;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;

/**
 * Created by jonny on 15/09/15.
 */
public interface iDevice {
    void run();
    void init(Model model);

    boolean isSingleShot();
    void setSingleShot(boolean singleShot);
    boolean isActive();
    void setActive(boolean running);

    String getDeviceId();
    void setDeviceType(String device_key);
    String getDeviceType();

    void deserialize(DataInputStream is) throws IOException;
    void serialize(DataOutputStream os) throws IOException;


    Object getJSONData() throws Exception;

    void loadJSONData(Object json_data) throws NoSuchFieldException, IllegalAccessException, ClassNotFoundException, InstantiationException, NoSuchMethodException, InvocationTargetException;

    void setDeviceId(String device_id);
}

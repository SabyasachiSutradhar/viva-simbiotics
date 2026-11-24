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

package simbiotics.library.loader.launcher;

import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.plugs.interfaces.iLauncher;

import java.util.HashMap;

/**
 * Created by jonny on 14/05/16.
 */
public class MultiLauncher implements iLauncher {

    public void boot(HashMap<String, Object> data){
        Model model = resolveJavaModel(SimbioticsConfig.model_file);
        processParameters();
        startSimulations(model);

    }

    public void processParameters(){

    }

    public void startSimulations(Model model){
        Simbiotics.initialise();
        Simbiotics.generateSimulatorAndParseParameters(model);
        Simbiotics.buildAndRun(model);
    }

    public Model resolveJavaModel(String class_path){
        try{
            Class java_class = Class.forName(class_path);
            Object object = java_class.newInstance();
            return (Model)object;
        }catch(ClassNotFoundException e){
            e.printStackTrace();
        }catch(InstantiationException e){
            e.printStackTrace();
        }catch(IllegalAccessException e){
            e.printStackTrace();
        }
        return null;
    }
}
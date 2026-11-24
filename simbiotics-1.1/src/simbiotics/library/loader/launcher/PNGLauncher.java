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
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.interfaces.iLauncher;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.library.models._ding.ImageRenderer;
import simbiotics.visualisation.renderer.basic.GeometryDecoder;
import simbiotics.visualisation.renderer.basic.GeometryGUI;
import simbiotics.visualisation.renderer.basic.GeometryTokenProcessor;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 14/05/16.
 */
public class PNGLauncher implements iLauncher {
    public void boot(HashMap<String, Object> data){
        try{
            ImageRenderer renderer = new ImageRenderer();
            renderer.mode = "figure";
            renderer.decoder = new GeometryDecoder();
            renderer.gui_builder = new GeometryGUI();
            renderer.addParser("token_parser", new GeometryTokenProcessor());
            System.out.println("PNGLauncher : Rendering [" + SimbioticsConfig.model_file + "]");
            renderer.load(SimbioticsConfig.model_file);
            renderer.buildGUI();

            ColourSchemeManager.loadScheme(String.valueOf(data.get("colour")));

            for(Map.Entry<String, Object> item : data.entrySet())
                System.out.println(item.getKey() + " -> " + item.getValue());

            double scale = resolveParameter("scale", data);
            double rot_x = resolveParameter("rot_x", data);
            double rot_y = resolveParameter("rot_y", data);
            double rot_z = resolveParameter("rot_z", data);
            double pos_x = resolveParameter("pos_x", data);
            double pos_y = resolveParameter("pos_y", data);
            double pos_z = resolveParameter("pos_z", data);

            System.out.print("\nRenderer parameters:\n");
            System.out.println("\tscale: " + scale);
            System.out.println("\trotation x: " + rot_x);
            System.out.println("\trotation y: " + rot_y);
            System.out.println("\trotation z: " + rot_z);
            System.out.println("\tposition x: " + pos_x);
            System.out.println("\tposition y: " + pos_y);
            System.out.println("\tposition z: " + pos_z);

            renderer.gui.canvas.rotateAroundX(rot_x);//8);
            renderer.gui.canvas.rotateAroundY(rot_y);//8);
            renderer.gui.canvas.rotateAroundZ(rot_z);//8);
            renderer.gui.canvas.setScale(scale);
            GUIFrame.getCurrent().canvas.setCenter(Axis.X, pos_x);//-100);
            GUIFrame.getCurrent().canvas.setCenter(Axis.Y, pos_y);//-80);
            GUIFrame.getCurrent().canvas.setCenter(Axis.Z, pos_z);//200);
            try{
                Thread.sleep(0);
            }catch(InterruptedException e){
                e.printStackTrace();
            }
            GUIFrame.saveScreenShot(GUIFrame.getCurrent().canvas, SimbioticsConfig.model_file.replace(".csv", ".png"));
            Simbiotics.exit();
        }catch(IOException e){
            e.printStackTrace();
        }
    }

    public double resolveParameter(String parameter_id, HashMap<String, Object> data){
        double value;
        try{
            value = Double.parseDouble(String.valueOf(data.get(parameter_id)));
        }catch(Exception e){
            return 0.0;
        }
        return value;
    }
}
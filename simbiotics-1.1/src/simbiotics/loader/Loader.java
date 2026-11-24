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

package simbiotics.loader;

import simbiotics.core.engine.Simbiotics;
import simbiotics.visualisation.ui.GUIManager;
import simbiotics.core.engine.Library;
import simbiotics.plugs.interfaces.iLauncher;
import simbiotics.core.solvers.SolverManager;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.library.loader.launcher.*;
import simbiotics.library.loader.parsers.ConfigParser;
import simbiotics.library.loader.parsers.InputParser;
import simbiotics.library.loader.parsers.JSONModelParser;
import simbiotics.core.engine.Constants;
import simbiotics.utils.tools.Units;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 14/05/16.
 */
public class Loader {

    public static SimbioticsConfig configuration;
    /**
     * Simbiotics entry point
     */
    public static void main(String[] args){

        System.out.println("\n\n");
        System.out.println("======== Simbiotics "+ Simbiotics.version+ " ========");
        System.out.println("\nDeveloped by Jonathan Naylor, ICOS, Newcastle University");
        System.out.println("\n\n");

        // initialise simbiotics
        initialise();

        // load simbiotics config
        loadConfig();

        // load any parameters which overload the configuration file
        InputParser.interpeteArguments(args);

        // infer the launch mode for simbiotics
        inferLaunchMode();

        // load libraries
        loadLibraries();

        // start simbiotics
        boot();
    }

    // launcher library
    public static HashMap<String, iLauncher> launchers;
    public static HashMap<String, String> launch_modes;

    /**
     * Simbiotics launch mode
     */
    public static void inferLaunchMode(){
        if(SimbioticsConfig.launch_mode.equals("png"))
            return;
        SimbioticsConfig.launch_mode = resolveLaunchMode();
        System.out.println("Loader.inferLaunchMode() : Inferred launch mode [" + SimbioticsConfig.launch_mode + "]");
    }

    public static String resolveLaunchMode(){
        for(Map.Entry<String, String> launch_mode : Loader.launch_modes.entrySet())
            if(SimbioticsConfig.model_file.contains(launch_mode.getKey()))
                return launch_mode.getValue();
        return "java";
    }

    /**
     * Load a Simbiotics configuration file
     */
    public static SimbioticsConfig loadConfig(String config_file){
        SimbioticsConfig.config_file = config_file;
        ConfigParser config_parser = new ConfigParser();
        try{
            configuration = config_parser.parseConfig(config_file);
        }catch(NoSuchFieldException | IllegalAccessException e){
            e.printStackTrace();
        }
        return configuration;
    }
    public static SimbioticsConfig loadConfig(){
        return loadConfig(SimbioticsConfig.config_file);
    }

    /**
     * Boot the launcher
     */
    public static void boot(){
        boot(SimbioticsConfig.launch_mode);
    }
    public static void boot(String launch_mode){
        boot(resolveLauncher(SimbioticsConfig.launch_mode = launch_mode));
    }
    public static void boot(iLauncher launcher){
        boot(launcher, InputParser.getAnyAdditionalData());
    }
    public static void boot(iLauncher launcher, HashMap<String, Object> data){
        launcher.boot(data);
    }

    /**
     * Resolve a launcher object from the library via its mode id
     */
    public static iLauncher resolveLauncher(String launch_mode){
        return launchers.get(launch_mode);
    }


    /**
     * Initialise Sismbiotics
     */
    public static void initialise(){
        Constants.loadDefault();
        InputParser.loadDefault();
        Loader.loadDefault();
        Library.loadPublic();
        JSONModelParser.loadDefault();
        GUIManager.loadDefault();
        SolverManager.loadDefault();
        Units.loadDefault();
        ColourSchemeManager.loadDefault();
    }

    /**
     * Load external libraries
     */
    public static void loadLibraries(){
        System.out.println("\n======================================\n");
        try{
            addLibraryPath("jars");
        }catch(Exception e){
            e.printStackTrace();
        }
        System.out.println("\nLoader.loadLibraries() - working directory: " + System.getProperty("user.dir"));
        System.out.println("Loader.loadLibraries() - java.library.path: " + System.getProperty("java.library.path"));
        if(SimbioticsConfig.load_sbml){
            System.loadLibrary("sbmlj");
            System.out.println("\nLoader.initialise() : Successfully loaded 'sbml'");
            System.loadLibrary("sbmlsimj");
            System.out.println("Loader.initialise() : Successfully loaded 'sbmlsim'");
        }
        System.out.println("\n======================================\n");
    }

    /**
     * Add a path to java.library.path
     *
     * @param path_to_add   the path to be added (string)
     * @throws Exception
     */
    public static void addLibraryPath(String path_to_add) throws Exception {
        Field user_paths = ClassLoader.class.getDeclaredField("usr_paths");
        user_paths.setAccessible(true);
        String[] paths = (String[])user_paths.get(null);

        for(String path : paths)
            if(path.equals(path_to_add))
                return;

        String[] new_paths = Arrays.copyOf(paths, paths.length + 1);
        new_paths[new_paths.length - 1] = path_to_add;
        user_paths.set(null, new_paths);
    }

    /**
     * Load all launchers
     */
    public static void loadDefault(){
        launch_modes = new HashMap<>();
        launch_modes.put(".simbiotics.utils.json", "simbiotics/utils/json");
        launch_modes.put(".csv", "image");
        launch_modes.put(".ser", "serial");
        launch_modes.put(".srl", "serial");
        launch_modes.put(".json", "json");
        launch_modes.put(".sim", "sim");
        launch_modes.put(".ani", "animation");

        launchers = new HashMap<>();
        launchers.put("simbiotics/utils/json", new JSONLauncher());
        launchers.put("java", new JavaLauncher());
        launchers.put("serial", new SerialLauncher());
        launchers.put("image", new ImageLauncher());
        launchers.put("png", new PNGLauncher());
        launchers.put("animation", new AnimationLauncher());
        launchers.put("json", new JSONLauncher());
        launchers.put("sim", new MultiLauncher());
    }
}

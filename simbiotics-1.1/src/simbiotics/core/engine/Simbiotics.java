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

package simbiotics.core.engine;

import simbiotics.visualisation.ui.GUIManager;
import simbiotics.core.model.Model;
import simbiotics.core.model.SelfComposingModel;
import simbiotics.plugs.interfaces.iDevice;
import simbiotics.core.model.World;
import cx3dp.parallelization.ObjectHandler.ThreadHandler;
import cx3dp.parallelization.communication.Hosts;
import cx3dp.parallelization.communication.Server;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import cx3dp.simulation.SimulationState;
import simbiotics.library.devices.video.Camera;
import simbiotics.utils.files.FileManager;
import simbiotics.utils.tools.deserialisation.Installer;

import java.io.*;

/**
 * Created by jonny on 27/01/16.
 */
public class Simbiotics {

    // title for the window - this is used in 'bioform.gui.graphics.render.GUIFrame.init()'
    public static String application_title = "Simbiotics";
    public static String version = "1.1";



    ////////////////////////////////////////////////////////////////////////
    ////////////////	   Generate Simbiotics            	////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Generate a model of a given type **/
    public static Model generateModel(String model_type){
        Class model_class = Library.model_types.get(model_type);
        Model model = null;

        try{
            model = (Model)model_class.getConstructor().newInstance();
        }catch(Exception e){
            System.err.println("Simbiotics.generateModel() : Error! Could not create a model.");
            System.out.println("Simbiotics.generateModel() : Error! Could not create a model.");
            e.printStackTrace();
        }

        return model;
    }

    /** Generate a simulator for a given model **/
    public static Simulator generateSimulatorAndParseParameters(Model model){
        Simulator simulator = new Simulator();
        model.setSimulator(simulator);
        model.parseParameters();
        return simulator;
    }

    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Simbiotics util             ////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Initialise the Simbiotics server and threads **/
    public static void initialise(){
        Server.getServer().getPort();
        new Thread(Server.getServer()).start();
        Hosts.getHosts();
        ThreadHandler.init();
        SimulationState.getLocal();
        displayHostInformation();
    }

    /** Build the model and simulator, then run the simulation **/
    public static void buildAndRun(Model model){
        buildAndRun(model, model.getSimulator());
    }
    public static void buildAndRun(Model model, Simulator simulator){
        model.build();
        if(SimbioticsConfig.gui)
            GUIManager.getInstance().build();
        simulator.buildAndRun();
    }

    /** Save and exit the application **/
    public static void saveAndExit(){
        World.getInstance().finishExporters();
        for(iDevice device : World.getInstance().getDevices().values())
            if(device instanceof Camera)
                ((Camera)device).stop();
        FileManager.saveModelFile(World.getInstance().getModel().getClass());
        exit();
    }


    /** Exit the application **/
    public static void exit(){
        System.out.println("\nclosing Simbiotics...\n");
        System.exit(0);
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	   Load JSON model file         ////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Load JSON file **/
    public static void loadJSON(){
        loadJSON(SimbioticsConfig.model_file);
    }

    public static void loadJSON(String model_file){
        SimbioticsConfig.model_file = model_file;
        SelfComposingModel model = (SelfComposingModel) generateModel("self_composing");
        Simbiotics.initialise();
        Simbiotics.generateSimulatorAndParseParameters(model);
        Simbiotics.buildAndRun(model);
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////        Load serialized file        ////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Load serial file **/
    public static void loadSerial(){
        loadSerial(SimbioticsConfig.model_file);
    }

    /** Load a serialized simulation state **/
    public static void loadSerial(String file_name){

        System.out.println("< Simbiotics - Loading >\n< ...loading serialized file from \t[" + file_name + "] >");

        // read in the data from the given file
        byte[] data = generateDataFromFile(new File(file_name));

        // initialise a bioform model and simulator
        Model model = generateModel("model");
        generateSimulatorAndParseParameters(model);

        // decompress the data and create the input stream
        // data = Compressor.decompress2(data);
        ByteArrayInputStream byte_stream = new ByteArrayInputStream(data);
        DataInputStream is = new DataInputStream(byte_stream);

        // deserialize the world (deserialize the state of the simulation)
        initialise();
        deserialize(is, byte_stream);
        System.out.println("< ...loading complete >!\n\n< running model... >");

        // run the model
        buildAndRun(model);
    }

    /** Deserialize a Simbiotics simulation **/
    public static void deserialize(DataInputStream is, ByteArrayInputStream byte_stream){
        try{
            //PartitionManagerResolver.getInstance().deserialize(is);
            DiffusionNodeManager.getInstance().deserialize(is);
            World.getInstance().deserialize(is);
            Installer.installAll();

        }catch(IOException e){
            e.printStackTrace();
        }finally{

            // close the input stream
            try{
                is.close();
                byte_stream.close();
            }catch(IOException e){
                e.printStackTrace();
            }
        }
    }

    /** Generate byte data from a given file **/
    public static byte[] generateDataFromFile(File file){

        // create the byte array to store the file data
        byte[] data = new byte[(int)file.length()];

        FileInputStream fin = null;
        try{
            fin = new FileInputStream(file);
            fin.read(data);
        }catch(IOException e){
            e.printStackTrace();
        }finally{
            try{
                fin.close();
            }catch(IOException e){
                e.printStackTrace();
            }
        }

        return data;
    }



    ////////////////////////////////////////////////////////////////////////
    ////////////////	   Save serial file           	////////////////////
    ////////////////////////////////////////////////////////////////////////

    /** Save the serialized simulation to the given file (involves serializing, then saving) **/
    public static void saveSerial(String file_name){

        System.out.println("< Simbiotics - Saving >");

        // create the output streams
        ByteArrayOutputStream byte_stream = new ByteArrayOutputStream();
        DataOutputStream os = new DataOutputStream(byte_stream);

        // pause the world
        ThreadHandler.setPause(true);

        // try and serialize the world (serialize state of the simulation)
        serialize(os, byte_stream);

        byte[] data = byte_stream.toByteArray();

        // compress the data
        compress(data);

        System.out.println("< ...saving serialized file to \t["+file_name+"] >");

        writeSerial(file_name, data);

        ThreadHandler.setPause(false);
        System.out.println("< ...saving complete! >");
    }

    /** Serialize the Simbiotics simulation **/
    public static void serialize(DataOutputStream os, ByteArrayOutputStream byte_stream){
        try{
            //PartitionManagerResolver.getInstance().serialize(os);
            DiffusionNodeManager.getInstance().serialize(os);
            World.getInstance().serialize(os);
        }catch(IOException e){
            e.printStackTrace();
        }finally{

            // close the output streams
            try{
                os.close();
                byte_stream.close();
            }catch(IOException e){
                e.printStackTrace();
            }
        }
    }

    /** Compress the given byte array data **/
    public static void compress(byte[] data){
        boolean is_null = data == null;
        // data = Compressor.compress2(data);
        if(data == null)
            System.out.println("< Simbiotics.saveSerial() : Compressed data is null - data was " + (is_null ? "" : "not ") + "null before compression. >");
        //byte []  compressed = Compressor.compress(data);
        //byte []  decompressed = Compressor.decompress(data);
    }

    /** Display host information **/
    public static void displayHostInformation(){
        System.out.println("\nLocal host: \t\t[" + Hosts.getLocalHost() + "]");
        System.out.println("Complex workers: \t[" + SimbioticsConfig.complex_workers + "]");
        System.out.println("Simple workers: \t[" + SimbioticsConfig.simple_workers + "]\n");
        System.out.println("\n======================================\n");
    }

    /** Write the byte array data (serialized simulation) to a the given file **/
    public static void writeSerial(String file_name, byte[] data){
        FileOutputStream fos = null;
        try{
            fos = new FileOutputStream(file_name);
            fos.write(data);
        }catch(IOException e){
            e.printStackTrace();
        }finally{
            try{
                fos.close();
            }catch(IOException e){
                e.printStackTrace();
            }
        }
    }


}

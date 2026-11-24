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

package simbiotics.utils.files;

import com.owlike.genson.Genson;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.library.loader.parsers.JSONBuffer;

import java.io.*;
import java.nio.channels.FileChannel;

/**
 * Created by jonny on 27/01/17.
 */
public class FileManager {

    public static void exportJSON(String json_file_name, JSONBuffer buffered_data){
        String json_data = new Genson().serialize(buffered_data);
        exportJSON(json_file_name, json_data);
    }

    public static void exportJSON(String json_file_name, String json_data){
        try{
            try (PrintStream out = new PrintStream(new FileOutputStream(json_file_name))) {
                out.print(json_data);
            }
        }catch(FileNotFoundException e){
            e.printStackTrace();
        }
    }

    public static void createDirectoryIfNonExistent(String directory_path){
        File directory = new File(directory_path);
        if(directory.exists())
            return;
        createDirectory(directory);
    }

    public static void createDirectory(String directory_path){
        createDirectory(new File(directory_path));
    }

    public static void createDirectory(File directory){
        boolean successful = directory.mkdirs();
        if(successful)
            System.out.println("FileManager.createDirectory() : Successfully created directory [ " + directory.getAbsolutePath() + "]");
        else
            System.out.println("FileManager.createDirectory() : Failed in create directory [ " + directory.getAbsolutePath() + "]");
    }

    public static String getClassFileLocation(Class my_class){
        String relative_path = my_class.toString();
        relative_path = relative_path.replace(".", "/");
        relative_path = relative_path.split(" ")[1];

        String root_path = my_class.getProtectionDomain().getCodeSource().getLocation().toExternalForm();
        root_path = root_path.replace("bin", "src");
        root_path = root_path.replace("file:", "");

        String path = root_path + relative_path;
        return path;
    }

    public static void saveModelFile(Class my_class){
        String file_path = getClassFileLocation(my_class);

        if(my_class.getSimpleName().equals("SelfComposingModel"))
            return;

        if(file_path.contains("simbiotics.jar"))
            file_path = System.getProperty("user.dir") + "/src/" + file_path.split("\\.jar")[1];

        try{
            String[] tokens =  file_path.split("/");
            String destination = tokens[tokens.length - 1];
            String full_destination = SimbioticsConfig.results_dir + destination;

            file_path = file_path + ".java";
            full_destination = full_destination + ".java";
            copyFile(file_path, full_destination);
        }catch(Exception e){
            System.out.println("FileManager.saveModelFile() : Error! Either the source of destination targets are invalid.");
        }
    }

    public static void copyFile(String source_file, String destination_file) throws IOException {
        copyFile(new File(source_file), new File(destination_file));
    }

    public static void copyFile(File source_file, File destination_file) throws IOException {
        if(!source_file.exists())
            return;
        if(!destination_file.exists())
            destination_file.createNewFile();

        FileChannel source = null;
        FileChannel destination = null;
        source = new FileInputStream(source_file).getChannel();
        destination = new FileOutputStream(destination_file).getChannel();

        if(destination != null && source != null)
            destination.transferFrom(source, 0, source.size());

        System.out.println("FileManager.copyFile() : \n\tCopying [" + source_file + "] \n\tto [" + destination_file + "]");

        if(source != null)
            source.close();

        if(destination != null)
            destination.close();


    }

    public static boolean removeFileIfExists(String file_name) {
        File file = new File(file_name);
        if(file.exists()){
            if(file.isDirectory()) {
                System.out.println("- FileManager detected that ["+file_name+"] is a directory - exiting the function and NOT removing the directory.");
                return false;
            }
            System.out.println("- FileManager removed existing [" + file_name + "]");
            return file.delete();
        }
        return false;
    }

    public static boolean fileExists(String file_name){
        return new File(file_name).exists();
    }
}

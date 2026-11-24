from kivy.app import App
from kivy.base import runTouchApp
from kivy.lang import Builder
from kivy.properties import ListProperty
from kivy.uix.boxlayout import BoxLayout
from kivy.properties import ObjectProperty, StringProperty
from kivy.core.window import Window
from kivy.uix.popup import Popup
from kivy.uix.textinput import TextInput
from kivy.uix.screenmanager import ScreenManager, Screen, FadeTransition
from kivy.base import EventLoop 
from kivy.uix.scrollview import ScrollView
from kivy.uix.gridlayout import GridLayout
from kivy.uix.widget import Widget
from kivy.uix.treeview import TreeView, TreeViewNode
from kivy.uix.treeview import TreeViewLabel
from kivy.uix.button import Button
from kivy.uix.floatlayout import FloatLayout
from kivy.uix.bubble import Bubble
from kivy.uix.label import Label
from kivy.config import Config
from kivy.uix.filechooser import FileChooserListView
from kivy.uix.dropdown import DropDown
from kivy.uix.actionbar import ActionButton
from kivy.graphics import Color, Rectangle
from kivy.uix.spinner import Spinner
from kivy.uix.switch import Switch
from kivy.adapters.simplelistadapter import SimpleListAdapter
from kivy.uix.listview import ListView
from kivy.adapters.listadapter import ListAdapter
from kivy.properties import ObjectProperty
from kivy.uix.listview import ListItemButton

from ast import literal_eval
import subprocess
import time
import random
import os
import json
import glob
import copy

from qWidgets import *
from qTreeWidgets import *

################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!
#		     Screens
################----------------------------------------------------------------!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!

class SimbioticsScreen(Screen):
    current_popup = None
    child = None
    path_to_simbiotics = ""
    simbiotics_root = os.getcwd()

    def loadLibrary(self):
        app = App.get_running_app()
        app.root.current = "library_tree"
        screen = app.root.get_screen('library_tree').load()
        self.closePopup()

    def closePopup(self):
        if self.current_popup:
            self.current_popup.dismiss()
            self.current_popup = None

    def click(self):
        pass
        #print "clicked"
   
    def open_popup(self, target):
        self.closePopup()
        if target == "create_edit_model":
            popup = ModelScreenPopup()
            popup.open()
            popup.target = target
            self.current_popup = popup
        if target == "run_model":
            popup = RunSelectScreenPopup()
            popup.open()
            popup.target = target
            self.current_popup = popup
        if target == "library_menu":
            popup = LibraryScreenPopup()
            popup.open()
            popup.target = target
            self.current_popup = popup
        if target == "visualisation":
            popup = VisualisationScreenPopup()
            popup.open()
            popup.target = target
            self.current_popup = popup
        if target == "render_image":
            popup = RenderImagePopup()
            popup.open()
            popup.target = target
            self.current_popup = popup
        if target == "render_video":
            popup = RenderVideoPopup()
            popup.open()
            popup.target = target
            self.current_popup = popup
    
    def renderImage(self, popup):
		image_file = popup.image_file.text
		exec_line = "java -jar "+str(self.path_to_simbiotics)+"simbiotics.jar -model "+image_file
		self.child = subprocess.Popen([exec_line], shell=True, stdout=open('stdout.txt', 'wb'), stderr=open('stderr.txt', 'wb'))
			
    def renderVideo(self, popup):
		root = popup.image_file.text
		directory = popup.directory.text
		start = popup.start_index.text
		end = popup.end_index.text
		interval = popup.interval.text
		sleep_time = popup.sleep_time.text
		
		exec_line = "java -jar "+str(self.path_to_simbiotics)+"simbiotics.jar -config configs/animation.json -launch_mode animation -renderer_start "+str(start)+" -renderer_end "+str(end)+" -renderer_interval "+str(interval)+" -renderer_sleep_time "+str(sleep_time)+" -renderer_root "+root+" -renderer_directory "+directory
		self.child = subprocess.Popen([exec_line], shell=True, stdout=open('stdout.txt', 'wb'), stderr=open('stderr.txt', 'wb'))
		
    def browse_folder(self, target, overload_dir=True):
		the_popup = CustomPopup();
		the_popup.open()
		the_popup.overload_dir = overload_dir
		CustomPopup.target = target
		
################----------------------------------------------------------------
#		    Run Screen						
################----------------------------------------------------------------


class RunSelectScreenPopup(Popup):
    models_path = "src/simbiotics/library/models/"
    tree = None
    tree_obj = None
    config_file = "example_config.json"
    current_popup = None
    selected = None

    def load(self, popup):
        app = App.get_running_app()
        self.populate_library(self.models_path)

        self.tree_obj = popup.tree
        self.populate_tree(popup.tree, None, self.tree)

    def populate_library(self, root):
        self.tree = json.loads(subprocess.check_output(["tree -J "+ root], shell=True))

    def populate_tree(self, tree_view, parent, node):
        self.populate_tree_view(tree_view, parent, node[0], self.models_path)
        
    def populate_tree_view(self, tree_view, parent, node, path):
        if 'name' in node:
            if parent is None:
                tree_node = tree_view.add_node(LoadExampleButton(text=node["name"], path=path, color_selected=[0.8, 0,95, 0.95, 1], is_open=True, on_touch_up=self.touch))
            else:
                tree_node = tree_view.add_node(LoadExampleButton(text=node["name"], path=path, color_selected=[0.8, 0,95, 0.95, 1], is_open=False, on_touch_up=self.touch), parent)

        if 'contents' not in node:
            return

        for child_node in node['contents']:
            if(path == str(node['name'])):
                new_path = self.models_path
            else:
                new_path = str(path)+str(node['name'])+"/"
            self.populate_tree_view(tree_view, tree_node, child_node, new_path)

    def touch(self, *args, **kwargs):
        tree_view_label, motion = args

        if tree_view_label.is_selected and self.selected != tree_view_label:
            self.selected = tree_view_label 
        

    def run(self):
        app = App.get_running_app()
        screen = app.root.get_screen('run')
        the_model_file = screen.ids.model_file_input.text
        the_config_file = screen.ids.config_file_input.text
        the_parameter_file = screen.ids.parameter_file_input.text
        the_results_directory = screen.ids.results_directory_input.text
        data = []
        data.append(the_model_file)
        data.append(the_config_file)
        data.append(the_parameter_file)
        data.append(the_results_directory)
        data.append("1024")
        data.append("4096")
        simbiotics = Simbiotics()
        simbiotics.runSimbiotics(data)

    # Opens Popup when called
    def open_popup(self, the_target):

        app = App.get_running_app()
        screen = app.root.get_screen('simbiotics')
        screen.closePopup()
        if the_target == "run_example_model":
            the_popup = OpenEditModelPopup()
            the_popup.open()
            OpenEditModelPopup.target = the_target
            the_popup.the_text.text = "simbiotics.library.examples.Model1_Aggregation.java"
            if the_popup.the_text.text.isspace():
                the_popup.the_text.text = "example_model.json"
            self.load(the_popup)
            screen.current_popup = the_popup
            return
        if the_target == "run_custom_model":
            the_popup = RunPopup()
            the_popup.open()
            the_popup.target = the_target
            screen.current_popup = the_popup
            return


################----------------------------------------------------------------
#		    Model Screen						
################----------------------------------------------------------------

class ModelScreen(Screen):
    current_popup = None

    def closePopup(self):
        if self.current_popup:
            self.current_popup.dismiss()
            self.current_popup = None

################----------------------------------------------------------------
#		    Library Screen						
################----------------------------------------------------------------

class LibraryScreenPopup(Popup):
    pass

class VisualisationScreenPopup(Popup):
    pass

################----------------------------------------------------------------
#		    Library Tree Screen						
################----------------------------------------------------------------

class LibraryTreeScreen(Screen):
    tree = {}
    selected = None
    full_path = ""
    library_path = "src/simbiotics/library/"

    def load(self):
        app = App.get_running_app()
        self.populate_library(self.library_path)
        self.populate_tree(app.root.get_screen("library_tree").ids.the_tree, None, self.tree)

    def populate_library(self, root):
        self.tree = json.loads(subprocess.check_output(["tree -J "+ root], shell=True))

    def populate_tree(self, tree_view, parent, node):
        self.populate_tree_view(tree_view, parent, node[0], self.library_path)
        
    def populate_tree_view(self, tree_view, parent, node, path):
        if 'name' in node:
            if parent is None:
                tree_node = tree_view.add_node(TreeViewButton(background_color=[0.007, 0.05, 0.012, 1], text=node['name'], path=path, is_open=True, on_touch_up=self.touch))
            else:
                tree_node = tree_view.add_node(TreeViewButton(background_color=[0, 0, 0, 1], text=node['name'], path=path, is_open=False, on_touch_up=self.touch), parent)

        if 'contents' not in node:
            return


        for child_node in node['contents']:
            if(path == str(node['name'])):
                new_path = self.library_path
            else:
                new_path = str(path)+str(node['name'])+"/"
            self.populate_tree_view(tree_view, tree_node, child_node, new_path)
                
    def touch(self, *args, **kwargs):
        tree_view_label, motion = args

        if tree_view_label.is_selected and self.selected != tree_view_label:
            self.selected = tree_view_label
            self.full_path = tree_view_label.path+tree_view_label.text
            self.loadJava()

    def getSelectionDescription(self):
        return "Example description"
   
    def loadDescription(self):
        app = App.get_running_app()
        app.root.get_screen("library_tree").ids.library_display.text = self.getSelectionDescription()

    def loadProperties(self):
        pass

    def loadJava(self):
        if ".java" in self.full_path:
            f = open(self.full_path, 'r') 
            app = App.get_running_app()
            app.root.get_screen("library_tree").ids.library_display.text = str(f.read())

class ColourScreen(Screen):
    colour = ListProperty([1., 0., 0., 1.])

class VisualisationScreen(Screen):
    pass

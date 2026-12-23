package org.lwjgl.opengl;
public class GL11 {
public static final int GL_QUADS=0x0007;
public static final int GL_SRC_ALPHA=0x0302;
public static final int GL_ONE_MINUS_SRC_ALPHA=0x0303;
public static final int GL_CULL_FACE=0x0B44;
public static final int GL_LIGHTING=0x0B50;
public static final int GL_FOG=0x0B60;
public static final int GL_DEPTH_TEST=0x0B71;
public static final int GL_ALPHA_TEST=0x0BC0;
public static final int GL_BLEND=0x0BE2;
public static final int GL_SCISSOR_TEST=0x0C11;
public static final int GL_TEXTURE_2D=0x0DE1;
public static final int GL_RGB=0x1907;
public static final int GL_MODELVIEW=0x1700;
public static final int GL_PROJECTION=0x1701;
public static final int GL_TEXTURE=0x1702;
public static final int GL_NEAREST=0x2600;
public static final int GL_TEXTURE_MAG_FILTER=0x2800;
public static final int GL_TEXTURE_MIN_FILTER=0x2801;
public static final int GL_TEXTURE_ENV_MODE=0x2200;
public static final int GL_TEXTURE_ENV=0x2300;
public static final int GL_MODULATE=0x2100;
public static final int GL_ALL_ATTRIB_BITS=0x000FFFFF;
public static void glPushMatrix() {}
public static void glPopMatrix() {}
public static void glTranslatef(float x,float y,float z) {}
public static int glGenTextures() {return 0;}
public static void glBindTexture(int t,int i) {}
public static void glTexParameteri(int a,int b,int c) {}
public static void glTexEnvi(int a,int b,int c) {}
public static void glCopyTexImage2D(int a,int b,int c,int d,int e,int f,int g,int h) {}
public static void glCopyTexSubImage2D(int a,int b,int c,int d,int e,int f,int g,int h) {}
public static void glPushAttrib(int m) {}
public static void glPopAttrib() {}
public static void glEnable(int c) {}
public static void glDisable(int c) {}
public static void glBlendFunc(int a,int b) {}
public static void glDepthMask(boolean b) {}
public static void glColorMask(boolean a,boolean b,boolean c,boolean d) {}
public static void glMatrixMode(int m) {}
public static void glLoadIdentity() {}
public static void glColor4f(float r,float g,float b,float a) {}
public static void glBegin(int m) {}
public static void glTexCoord2f(float u,float v) {}
public static void glVertex2f(float x,float y) {}
public static void glEnd() {}
public static int glGetInteger(int p) {return 0;}
}

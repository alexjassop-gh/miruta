package mx.alexjp.mirutamovil;

import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Only explicitly shared JSON files, read-only; never database or raw GPS. */
public class ShareProvider extends ContentProvider {
    @Override public boolean onCreate(){return true;}
    private File file(Uri u)throws FileNotFoundException{
        String n=u.getLastPathSegment();
        if(u.getPathSegments().size()!=1||n==null||!n.matches("MiRuta-[a-zA-Z0-9-]+\\.json"))throw new FileNotFoundException();
        File f=new File(new File(getContext().getCacheDir(),"shares"),n);if(!f.isFile())throw new FileNotFoundException();return f;
    }
    @Override public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
        if(!"r".equals(mode))throw new FileNotFoundException("read only");return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri u,String[] projection,String selection,String[] args,String sort){
        try{File f=file(u);String[] columns=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
            MatrixCursor c=new MatrixCursor(columns);Object[] row=new Object[columns.length];
            for(int i=0;i<columns.length;i++){if(OpenableColumns.DISPLAY_NAME.equals(columns[i]))row[i]=f.getName();else if(OpenableColumns.SIZE.equals(columns[i]))row[i]=f.length();}c.addRow(row);return c;
        }catch(FileNotFoundException e){return null;}
    }
    @Override public String getType(Uri u){return "application/json";}
    @Override public Uri insert(Uri u,ContentValues values){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues values,String sel,String[] args){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String sel,String[] args){throw new UnsupportedOperationException();}
}


// 最终版收集器 - 使用data和dataList
(function() {
    console.log('=== 最终版课程ID收集器 ===');
    
    var vue = document.querySelector('#app').__vue__;
    var courses = [];
    
    function collectFromArray(arr, name) {
        if (arr && arr.length > 0) {
            console.log('从 ' + name + ' 收集，共 ' + arr.length + ' 个元素');
            for (var i = 0; i < arr.length; i++) {
                var item = arr[i];
                if (item && item.kcid) {
                    courses.push({
                        kcid: item.kcid,
                        kcdm: item.kcdm || '',
                        kcmc: item.kcmc || item.kcmc_en || '',
                        kcsqid: item.kcsqid || '',
                        rwh: item.rwh || ''
                    });
                    console.log('  - ' + item.kcid + ' - ' + (item.kcmc || item.kcdm || '未知'));
                }
            }
        }
    }
    
    collectFromArray(vue.data, 'data');
    collectFromArray(vue.dataList, 'dataList');
    collectFromArray(vue.data1, 'data1');
    collectFromArray(vue.data2, 'data2');
    collectFromArray(vue.data3, 'data3');
    
    if (courses.length > 0) {
        var result = {
            total: courses.length,
            timestamp: new Date().toISOString(),
            courses: courses
        };
        
        var jsonStr = JSON.stringify(result, null, 2);
        
        var textarea = document.createElement('textarea');
        textarea.value = jsonStr;
        document.body.appendChild(textarea);
        textarea.select();
        document.execCommand('copy');
        document.body.removeChild(textarea);
        
        var blob = new Blob([jsonStr], { type: 'application/json' });
        var url = URL.createObjectURL(blob);
        var a = document.createElement('a');
        a.href = url;
        a.download = 'course_ids.json';
        document.body.appendChild(a);
        a.click();
        document.body.removeChild(a);
        URL.revokeObjectURL(url);
        
        console.log('\n=== 完成！===');
        console.log('共收集 ' + courses.length + ' 个课程');
        console.log('已复制到剪贴板');
        console.log('已下载 course_ids.json');
    } else {
        console.log('未找到带kcid的数据');
        console.log('原始data:', vue.data);
        console.log('原始dataList:', vue.dataList);
    }
})();
